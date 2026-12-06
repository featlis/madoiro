package jp.featlis.madoiro.ui.light

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import jp.featlis.madoiro.ui.theme.MadoiroMotionEasing
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot

data class LightRippleIndication(
    private val color: Color,
    private val bounded: Boolean = true,
    private val animationsEnabled: Boolean = true,
) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode {
        return LightRippleNode(
            interactionSource = interactionSource,
            color = color,
            bounded = bounded,
            animationsEnabled = animationsEnabled,
        )
    }

    private class LightRippleNode(
        private val interactionSource: InteractionSource,
        private val color: Color,
        private val bounded: Boolean,
        private val animationsEnabled: Boolean,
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
                clipRect {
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
