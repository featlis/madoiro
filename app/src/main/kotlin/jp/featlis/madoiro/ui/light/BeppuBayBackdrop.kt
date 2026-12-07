package jp.featlis.madoiro.ui.light

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.LightIntensity
import jp.featlis.madoiro.domain.model.LightMotion
import jp.featlis.madoiro.domain.model.TimeScene
import kotlin.math.sin

private data class StarPoint(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val alpha: Float,
)

private val NIGHT_STARS = listOf(
    StarPoint(0.08f, 0.09f, 1.1f, 0.62f),
    StarPoint(0.15f, 0.16f, 0.9f, 0.45f),
    StarPoint(0.22f, 0.06f, 1.3f, 0.72f),
    StarPoint(0.29f, 0.21f, 0.8f, 0.40f),
    StarPoint(0.34f, 0.12f, 1.1f, 0.55f),
    StarPoint(0.41f, 0.05f, 1.0f, 0.58f),
    StarPoint(0.47f, 0.19f, 1.2f, 0.65f),
    StarPoint(0.53f, 0.10f, 0.9f, 0.42f),
    StarPoint(0.59f, 0.24f, 1.0f, 0.50f),
    StarPoint(0.64f, 0.07f, 1.3f, 0.75f),
    StarPoint(0.71f, 0.14f, 0.8f, 0.40f),
    StarPoint(0.83f, 0.09f, 1.1f, 0.60f),
    StarPoint(0.90f, 0.18f, 1.2f, 0.68f),
    StarPoint(0.94f, 0.08f, 0.9f, 0.48f),
    StarPoint(0.12f, 0.28f, 0.9f, 0.36f),
    StarPoint(0.25f, 0.31f, 1.0f, 0.42f),
    StarPoint(0.38f, 0.27f, 0.8f, 0.34f),
    StarPoint(0.52f, 0.30f, 1.1f, 0.44f),
    StarPoint(0.67f, 0.29f, 0.9f, 0.38f),
    StarPoint(0.81f, 0.26f, 1.0f, 0.46f),
    StarPoint(0.88f, 0.32f, 0.8f, 0.32f),
    StarPoint(0.05f, 0.22f, 1.0f, 0.50f),
    StarPoint(0.44f, 0.14f, 0.8f, 0.36f),
    StarPoint(0.57f, 0.04f, 1.1f, 0.54f),
    StarPoint(0.74f, 0.04f, 0.9f, 0.44f),
    StarPoint(0.19f, 0.12f, 0.8f, 0.38f),
    StarPoint(0.32f, 0.03f, 1.0f, 0.52f),
    StarPoint(0.61f, 0.18f, 0.9f, 0.40f),
)

@Composable
fun BeppuBayBackdrop(
    palette: ResolvedScenePalette,
    modifier: Modifier = Modifier,
    horizonYRatio: Float = 0.44f,
    seaPathPhaseProvider: () -> Float = { 0f },
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Static cached background layer: paths and brushes rebuild only on size/palette/horizon changes.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val width = size.width
                    val height = size.height
                    val horizonY = height * horizonYRatio.coerceIn(0.25f, 0.65f)
                    val isBeppuBay = palette.backgroundStyle == BackgroundStyle.BEPPU_BAY

                    val skyBrush = if (isBeppuBay && width > 0f && height > 0f) {
                        Brush.verticalGradient(
                            0.0f to Color(palette.skyTopArgb),
                            0.62f to Color(palette.skyMidArgb),
                            1.0f to Color(palette.skyHorizonArgb),
                            startY = 0f,
                            endY = horizonY,
                        )
                    } else {
                        null
                    }
                    val seaBrush = if (isBeppuBay && width > 0f && height > 0f) {
                        Brush.verticalGradient(
                            0.0f to Color(palette.seaTopArgb),
                            1.0f to Color(palette.seaBottomArgb),
                            startY = horizonY,
                            endY = height,
                        )
                    } else {
                        null
                    }
                    val washBrush = if (!isBeppuBay && width > 0f && height > 0f && palette.wallpaperWashAlpha > 0f) {
                        Brush.verticalGradient(
                            0.0f to Color(palette.skyTopArgb).copy(alpha = palette.wallpaperWashAlpha),
                            0.48f to Color(palette.wallpaperWashArgb).copy(alpha = palette.wallpaperWashAlpha),
                            1.0f to Color(palette.seaBottomArgb).copy(alpha = palette.wallpaperWashAlpha),
                        )
                    } else {
                        null
                    }
                    val mountainPaths = if (isBeppuBay && width > 0f && height > 0f) {
                        buildMountainPaths(width = width, height = height, horizonY = horizonY)
                    } else {
                        null
                    }
                    val nightMoonPath = if (
                        isBeppuBay &&
                        width > 0f &&
                        height > 0f &&
                        (palette.blendFromScene == TimeScene.NIGHT || palette.blendToScene == TimeScene.NIGHT)
                    ) {
                        val baseRadius = minOf(width, height) * 0.065f
                        buildCrescentMoonPath(
                            center = Offset(width * 0.77f, horizonY * 0.34f),
                            radius = baseRadius * 0.72f,
                        )
                    } else {
                        null
                    }
                    val isPositiveBrightness = !isBeppuBay && palette.wallpaperBrightness > 0.001f
                    val brightnessVeilColor = when {
                        isBeppuBay -> Color.Transparent
                        palette.wallpaperBrightness < -0.001f ->
                            Color.Black.copy(alpha = (-palette.wallpaperBrightness).coerceIn(0f, 0.50f))
                        isPositiveBrightness ->
                            Color(0xFFFFF8EC).copy(
                                alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    (palette.wallpaperBrightness * 0.55f).coerceIn(0f, 0.28f)
                                } else {
                                    (palette.wallpaperBrightness * 0.36f).coerceIn(0f, 0.18f)
                                },
                            )
                        else -> Color.Transparent
                    }

                    onDrawBehind {
                        if (width <= 0f || height <= 0f) return@onDrawBehind

                        if (isBeppuBay) {
                            skyBrush?.let {
                                drawRect(
                                    brush = it,
                                    topLeft = Offset.Zero,
                                    size = Size(width, horizonY),
                                )
                            }

                            val fromWeight = (1f - palette.blendFraction).coerceIn(0f, 1f)
                            val toWeight = palette.blendFraction.coerceIn(0f, 1f)
                            if (palette.blendFromScene == palette.blendToScene || toWeight <= 0.001f) {
                                drawSceneAtmosphere(
                                    scene = palette.blendFromScene,
                                    alphaWeight = 1f,
                                    horizonY = horizonY,
                                    celestialColor = Color(palette.celestialArgb),
                                    horizonGlowColor = Color(palette.skyHorizonArgb),
                                    cachedMoonPath = nightMoonPath,
                                )
                            } else {
                                if (fromWeight > 0.01f) {
                                    drawSceneAtmosphere(
                                        scene = palette.blendFromScene,
                                        alphaWeight = fromWeight,
                                        horizonY = horizonY,
                                        celestialColor = Color(palette.celestialArgb),
                                        horizonGlowColor = Color(palette.skyHorizonArgb),
                                        cachedMoonPath = nightMoonPath,
                                    )
                                }
                                if (toWeight > 0.01f) {
                                    drawSceneAtmosphere(
                                        scene = palette.blendToScene,
                                        alphaWeight = toWeight,
                                        horizonY = horizonY,
                                        celestialColor = Color(palette.celestialArgb),
                                        horizonGlowColor = Color(palette.skyHorizonArgb),
                                        cachedMoonPath = nightMoonPath,
                                    )
                                }
                            }

                            mountainPaths?.let { (farPath, nearPath) ->
                                drawPath(path = farPath, color = Color(palette.mountainFarArgb))
                                drawPath(path = nearPath, color = Color(palette.mountainNearArgb))
                            }

                            seaBrush?.let {
                                drawRect(
                                    brush = it,
                                    topLeft = Offset(0f, horizonY),
                                    size = Size(width, height - horizonY),
                                )
                            }
                        } else {
                            if (brightnessVeilColor.alpha > 0.001f) {
                                val positiveBlend = if (isPositiveBrightness && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    BlendMode.Softlight
                                } else {
                                    BlendMode.SrcOver
                                }
                                drawRect(
                                    color = brightnessVeilColor,
                                    topLeft = Offset.Zero,
                                    size = size,
                                    blendMode = positiveBlend,
                                )
                            }
                            washBrush?.let {
                                drawRect(
                                    brush = it,
                                    topLeft = Offset.Zero,
                                    size = size,
                                )
                            }
                        }
                    }
                },
        )

        // Dynamic reflected light path on Beppu Bay (isolated draw layer; static sky/mountains stay cached).
        if (palette.backgroundStyle == BackgroundStyle.BEPPU_BAY && palette.lightMotion != LightMotion.OFF) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                if (width <= 0f || height <= 0f) return@Canvas
                val horizonY = height * horizonYRatio.coerceIn(0.25f, 0.65f)
                drawLightPath(
                    palette = palette,
                    horizonY = horizonY,
                    phaseRadians = seaPathPhaseProvider(),
                )
            }
        }

        // Protective scrim layer sits atop both static backdrop and dynamic sea path.
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (palette.scrimAlpha > 0.001f) {
                drawRect(
                    color = Color(palette.scrimArgb).copy(alpha = palette.scrimAlpha),
                    topLeft = Offset.Zero,
                    size = size,
                )
            }
        }
    }
}

private fun DrawScope.drawSceneAtmosphere(
    scene: TimeScene,
    alphaWeight: Float,
    horizonY: Float,
    celestialColor: Color,
    horizonGlowColor: Color,
    cachedMoonPath: Path?,
) {
    val width = size.width
    val baseRadius = minOf(width, size.height) * 0.065f

    when (scene) {
        TimeScene.DAWN -> {
            val center = Offset(width * 0.68f, horizonY - baseRadius * 0.35f)
            drawSunWithHalo(center, baseRadius * 0.88f, celestialColor, alphaWeight * 0.90f)
        }

        TimeScene.MORNING -> {
            val center = Offset(width * 0.72f, horizonY * 0.62f)
            drawSunWithHalo(center, baseRadius * 0.92f, celestialColor, alphaWeight * 0.95f)
        }

        TimeScene.DAY -> {
            val center = Offset(width * 0.76f, horizonY * 0.34f)
            drawSunWithHalo(center, baseRadius * 0.85f, celestialColor, alphaWeight * 0.95f)
            drawDayClouds(horizonY, alphaWeight)
        }

        TimeScene.EVENING -> {
            val hazeHeight = horizonY * 0.42f
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    1.0f to horizonGlowColor.copy(alpha = 0.34f * alphaWeight),
                    startY = horizonY - hazeHeight,
                    endY = horizonY,
                ),
                topLeft = Offset(0f, horizonY - hazeHeight),
                size = Size(width, hazeHeight),
            )
            val center = Offset(width * 0.66f, horizonY - baseRadius * 0.30f)
            drawSunWithHalo(center, baseRadius * 1.05f, celestialColor, alphaWeight * 0.95f)
        }

        TimeScene.NIGHT -> {
            NIGHT_STARS.forEach { star ->
                val starCenter = Offset(width * star.xFrac, horizonY * star.yFrac)
                drawCircle(
                    color = celestialColor.copy(alpha = star.alpha * alphaWeight),
                    radius = star.radiusDp.dp.toPx(),
                    center = starCenter,
                )
            }
            if (cachedMoonPath != null) {
                drawPath(path = cachedMoonPath, color = celestialColor.copy(alpha = 0.92f * alphaWeight))
            } else {
                val moonPath = buildCrescentMoonPath(
                    center = Offset(width * 0.77f, horizonY * 0.34f),
                    radius = baseRadius * 0.72f,
                )
                drawPath(path = moonPath, color = celestialColor.copy(alpha = 0.92f * alphaWeight))
            }
        }
    }
}

private fun DrawScope.drawSunWithHalo(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float,
) {
    val haloRadius = radius * 3.4f
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to color.copy(alpha = 0.42f * alpha),
            0.45f to color.copy(alpha = 0.16f * alpha),
            1.0f to Color.Transparent,
            center = center,
            radius = haloRadius,
        ),
        radius = haloRadius,
        center = center,
    )
    drawCircle(
        color = color.copy(alpha = alpha),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawDayClouds(
    horizonY: Float,
    alphaWeight: Float,
) {
    val width = size.width
    val clouds = listOf(
        Triple(Offset(width * 0.24f, horizonY * 0.38f), width * 0.24f, 0.60f),
        Triple(Offset(width * 0.56f, horizonY * 0.25f), width * 0.28f, 0.72f),
        Triple(Offset(width * 0.84f, horizonY * 0.52f), width * 0.20f, 0.55f),
    )
    clouds.forEach { (center, cloudWidth, cloudAlpha) ->
        val effectiveAlpha = cloudAlpha * alphaWeight
        val h = cloudWidth * 0.22f
        val puffColor = Color.White.copy(alpha = effectiveAlpha)
        drawOval(
            color = puffColor,
            topLeft = Offset(center.x - cloudWidth * 0.5f, center.y - h * 0.45f),
            size = Size(cloudWidth, h),
        )
        drawOval(
            color = puffColor,
            topLeft = Offset(center.x - cloudWidth * 0.32f, center.y - h * 0.82f),
            size = Size(cloudWidth * 0.54f, h * 0.92f),
        )
        drawOval(
            color = puffColor,
            topLeft = Offset(center.x - cloudWidth * 0.04f, center.y - h * 0.70f),
            size = Size(cloudWidth * 0.42f, h * 0.80f),
        )
    }
}

private fun buildCrescentMoonPath(
    center: Offset,
    radius: Float,
): Path {
    val outer = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = center.x - radius,
                top = center.y - radius,
                right = center.x + radius,
                bottom = center.y + radius,
            ),
        )
    }
    val cutoutOffset = Offset(center.x + radius * 0.42f, center.y - radius * 0.18f)
    val cutoutRadius = radius * 0.88f
    val cutout = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = cutoutOffset.x - cutoutRadius,
                top = cutoutOffset.y - cutoutRadius,
                right = cutoutOffset.x + cutoutRadius,
                bottom = cutoutOffset.y + cutoutRadius,
            ),
        )
    }
    return Path.combine(PathOperation.Difference, outer, cutout)
}

private fun buildMountainPaths(
    width: Float,
    height: Float,
    horizonY: Float,
): Pair<Path, Path> {
    val w = width
    val ridgeHeight = minOf(height * 0.095f, horizonY * 0.30f)

    val farPath = Path().apply {
        moveTo(0f, horizonY + 1f)
        lineTo(0f, horizonY - ridgeHeight * 0.36f)
        cubicTo(
            w * 0.14f, horizonY - ridgeHeight * 0.74f,
            w * 0.25f, horizonY - ridgeHeight * 0.92f,
            w * 0.38f, horizonY - ridgeHeight * 0.58f,
        )
        cubicTo(
            w * 0.50f, horizonY - ridgeHeight * 0.28f,
            w * 0.62f, horizonY - ridgeHeight * 0.84f,
            w * 0.76f, horizonY - ridgeHeight * 0.62f,
        )
        cubicTo(
            w * 0.88f, horizonY - ridgeHeight * 0.44f,
            w * 0.95f, horizonY - ridgeHeight * 0.52f,
            w, horizonY - ridgeHeight * 0.34f,
        )
        lineTo(w, horizonY + 1f)
        close()
    }

    val nearPath = Path().apply {
        moveTo(0f, horizonY + 1f)
        lineTo(0f, horizonY - ridgeHeight * 0.22f)
        cubicTo(
            w * 0.10f, horizonY - ridgeHeight * 0.52f,
            w * 0.20f, horizonY - ridgeHeight * 0.42f,
            w * 0.31f, horizonY - ridgeHeight * 0.25f,
        )
        cubicTo(
            w * 0.44f, horizonY - ridgeHeight * 0.08f,
            w * 0.54f, horizonY - ridgeHeight * 0.48f,
            w * 0.68f, horizonY - ridgeHeight * 0.28f,
        )
        cubicTo(
            w * 0.80f, horizonY - ridgeHeight * 0.12f,
            w * 0.90f, horizonY - ridgeHeight * 0.32f,
            w, horizonY - ridgeHeight * 0.18f,
        )
        lineTo(w, horizonY + 1f)
        close()
    }
    return farPath to nearPath
}

private fun DrawScope.drawLightPath(
    palette: ResolvedScenePalette,
    horizonY: Float,
    phaseRadians: Float,
) {
    val width = size.width
    val seaHeight = size.height - horizonY
    if (seaHeight <= 0f) return

    val fromWeight = (1f - palette.blendFraction).coerceIn(0f, 1f)
    val toWeight = palette.blendFraction.coerceIn(0f, 1f)
    val isEveningWeight = (if (palette.blendFromScene == TimeScene.EVENING) fromWeight else 0f) +
        (if (palette.blendToScene == TimeScene.EVENING) toWeight else 0f)
    val isNightWeight = (if (palette.blendFromScene == TimeScene.NIGHT) fromWeight else 0f) +
        (if (palette.blendToScene == TimeScene.NIGHT) toWeight else 0f)

    val intensityFactor = when (palette.lightIntensity) {
        LightIntensity.WEAK -> 0.55f
        LightIntensity.MEDIUM -> 1.0f
        LightIntensity.STRONG -> 1.65f
    }

    val pathDepthFraction = 0.42f + isEveningWeight * 0.34f + isNightWeight * 0.08f
    val shimmerCount = 12 + (isEveningWeight * 6f).toInt()
    val maxHalfWidth = width * (0.14f + isEveningWeight * 0.04f) * (0.90f + 0.15f * intensityFactor)
    val centerX = width * (0.68f + isNightWeight * 0.08f)
    val lightColor = Color(palette.lightPathArgb)

    for (i in 0 until shimmerCount) {
        val progress = i.toFloat() / shimmerCount.toFloat()
        val y = horizonY + 8.dp.toPx() + seaHeight * pathDepthFraction * (progress * progress * 0.65f + progress * 0.35f)
        val waveShift = sin(phaseRadians + progress * 4.2f) * width * 0.025f
        val shimmerPulse = 0.72f + 0.28f * sin(phaseRadians * 2f - progress * 5.0f)
        val halfW = maxHalfWidth * (1f - progress * 0.68f) * (if (i % 2 == 0) 1f else 0.72f)
        val alpha = ((0.34f - progress * 0.24f) * (0.85f + isEveningWeight * 0.25f) * intensityFactor * shimmerPulse)
            .coerceIn(0f, 0.85f)
        val strokeWidth = (2.8f - progress * 1.3f).dp.toPx()
        val cx = centerX + waveShift

        drawLine(
            brush = Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.35f to lightColor.copy(alpha = alpha),
                0.65f to lightColor.copy(alpha = alpha),
                1.0f to Color.Transparent,
                startX = cx - halfW,
                endX = cx + halfW,
            ),
            start = Offset(cx - halfW, y),
            end = Offset(cx + halfW, y),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}
