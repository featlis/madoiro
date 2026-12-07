package jp.featlis.madoiro.ui.light

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot

data class LightRippleIndication(
    private val color: Color,
    private val bounded: Boolean = true,
    private val animationsEnabled: Boolean = true,
    private val cornerRadius: Dp = 18.dp,
) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode {
        return LightRippleNode(
            interactionSource = interactionSource,
            color = color,
            bounded = bounded,
            animationsEnabled = animationsEnabled,
            cornerRadius = cornerRadius,
        )
    }

    private class LightRippleNode(
        private val interactionSource: InteractionSource,
        private val color: Color,
        private val bounded: Boolean,
        private val animationsEnabled: Boolean,
        private val cornerRadius: Dp,
    ) : Modifier.Node(), DrawModifierNode {

        private val radiusProgress = Animatable(0f)
        private val rippleAlpha = Animatable(0f)
        private var pressCenter: Offset = Offset.Unspecified
        private var animationJob: Job? = null

        override fun onAttach() {
            coroutineScope.launch {
                interactionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is PressInteraction.Press -> {
                            pressCenter = interaction.pressPosition
                            animationJob?.cancel()
                            animationJob = coroutineScope.launch {
                                if (animationsEnabled) {
                                    radiusProgress.snapTo(0f)
                                    rippleAlpha.snapTo(0.24f)
                                    launch {
                                        radiusProgress.animateTo(
                                            targetValue = 1f,
                                            animationSpec = tween(
                                                durationMillis = 200,
                                                easing = MadoiroMotionEasing,
                                            ),
                                        )
                                    }
                                } else {
                                    radiusProgress.snapTo(1f)
                                    rippleAlpha.snapTo(0.18f)
                                }
                            }
                        }

                        is PressInteraction.Release,
                        is PressInteraction.Cancel,
                        -> {
                            animationJob?.cancel()
                            animationJob = coroutineScope.launch {
                                if (animationsEnabled) {
                                    rippleAlpha.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(
                                            durationMillis = 200,
                                            easing = MadoiroMotionEasing,
                                        ),
                                    )
                                } else {
                                    rippleAlpha.snapTo(0f)
                                }
                            }
                        }
                    }
                    invalidateDraw()
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            val alpha = rippleAlpha.value
            if (alpha <= 0.001f) return

            val center = if (pressCenter == Offset.Unspecified) {
                Offset(size.width * 0.5f, size.height * 0.5f)
            } else {
                pressCenter
            }
            val maxRadius = hypot(
                maxOf(center.x, size.width - center.x),
                maxOf(center.y, size.height - center.y),
            ).coerceAtLeast(1f)
            val currentRadius = (maxRadius * radiusProgress.value).coerceAtLeast(1f)

            if (bounded) {
                val cornerPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f)
                val borderRadius = (currentRadius * 0.92f).coerceAtLeast(1f)
                clipRect {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to color.copy(alpha = alpha),
                            0.72f to color.copy(alpha = alpha * 0.52f),
                            1.0f to Color.Transparent,
                            center = center,
                            radius = currentRadius,
                        ),
                        radius = currentRadius,
                        center = center,
                    )
                    // Fluent Reveal Highlight: illuminate the rounded perimeter near the press point.
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            0.0f to Color.White.copy(alpha = (alpha * 2.2f).coerceIn(0f, 0.72f)),
                            0.45f to color.copy(alpha = (alpha * 2.4f).coerceIn(0f, 0.78f)),
                            1.0f to Color.Transparent,
                            center = center,
                            radius = borderRadius,
                        ),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            } else {
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to color.copy(alpha = alpha),
                        0.75f to color.copy(alpha = alpha * 0.55f),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = currentRadius,
                    ),
                    radius = currentRadius,
                    center = center,
                )
            }
        }
    }
}
