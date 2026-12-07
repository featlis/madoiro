package jp.featlis.madoiro.ui.light

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import jp.featlis.madoiro.domain.color.ResolvedScenePalette

fun Modifier.clockBacklightGlow(
    palette: ResolvedScenePalette,
    nonAmbientLightAlpha: Float,
    breathProvider: () -> Float = { 0.5f },
): Modifier = drawBehind {
    val breath = breathProvider().coerceIn(0f, 1f)
    val effectiveAlpha = palette.clockGlowAlpha * nonAmbientLightAlpha * (0.84f + 0.16f * breath)
    if (effectiveAlpha <= 0.001f || size.width <= 0f || size.height <= 0f) return@drawBehind

    val haloColor = Color(palette.clockGlowArgb)
    val coreColor = Color(palette.clockGlowCoreArgb)
    val haloRadius = maxOf(size.width, size.height) * 0.78f * palette.glowHaloScale * (0.94f + 0.12f * breath)
    val coreRadius = maxOf(size.width, size.height) * 0.48f * (0.94f + 0.10f * breath)
    val center = Offset(size.width * 0.46f, size.height * 0.50f)
    val glowBlend = if (palette.isLight) BlendMode.SrcOver else BlendMode.Screen

    val haloAlpha = (effectiveAlpha * 0.72f).coerceIn(0f, 0.92f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to haloColor.copy(alpha = haloAlpha),
            0.48f to haloColor.copy(alpha = haloAlpha * 0.42f),
            1.0f to Color.Transparent,
            center = center,
            radius = haloRadius,
        ),
        radius = haloRadius,
        center = center,
        blendMode = glowBlend,
    )

    val coreAlpha = (effectiveAlpha * 0.54f).coerceIn(0f, 0.90f)
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to coreColor.copy(alpha = coreAlpha),
            0.45f to coreColor.copy(alpha = coreAlpha * 0.40f),
            1.0f to Color.Transparent,
            center = center,
            radius = coreRadius,
        ),
        radius = coreRadius,
        center = center,
        blendMode = glowBlend,
    )
}
