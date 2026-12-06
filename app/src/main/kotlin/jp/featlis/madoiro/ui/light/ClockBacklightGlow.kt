package jp.featlis.madoiro.ui.light

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import jp.featlis.madoiro.domain.color.ResolvedScenePalette

fun Modifier.clockBacklightGlow(
    palette: ResolvedScenePalette,
    nonAmbientLightAlpha: Float,
): Modifier = drawBehind {
    val effectiveAlpha = palette.clockGlowAlpha * nonAmbientLightAlpha
    if (effectiveAlpha <= 0.001f || size.width <= 0f || size.height <= 0f) return@drawBehind

    val glowColor = Color(palette.clockGlowArgb)
    val radius = maxOf(size.width, size.height) * 0.78f
    val center = Offset(size.width * 0.46f, size.height * 0.50f)

    drawCircle(
        brush = Brush.radialGradient(
            0.0f to glowColor.copy(alpha = effectiveAlpha),
            0.52f to glowColor.copy(alpha = effectiveAlpha * 0.45f),
            1.0f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}
