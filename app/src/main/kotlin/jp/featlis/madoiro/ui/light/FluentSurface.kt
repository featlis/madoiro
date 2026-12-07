package jp.featlis.madoiro.ui.light

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.LightMotion

enum class FluentSurfaceVariant {
    ACRYLIC_CARD,
    ACRYLIC_SHEET,
    MICA_SHEET,
}

internal object FluentNoiseTileCache {
    private const val TILE_SIZE = 128

    private val lightNoiseBitmap: ImageBitmap by lazy { buildNoiseBitmap(alphaScale = 10) }
    private val darkNoiseBitmap: ImageBitmap by lazy { buildNoiseBitmap(alphaScale = 14) }

    fun brushForScene(isLight: Boolean): ShaderBrush {
        val tile = if (isLight) lightNoiseBitmap else darkNoiseBitmap
        return ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    }

    private fun buildNoiseBitmap(alphaScale: Int): ImageBitmap {
        val pixels = IntArray(TILE_SIZE * TILE_SIZE)
        var seed = 0x5F3759DF
        for (i in pixels.indices) {
            seed = seed * 1664525 + 1013904223
            val luma = (seed ushr 24) and 0xFF
            val grainAlpha = ((seed ushr 16) and 0x0F).coerceAtMost(alphaScale)
            val gray = if (luma >= 128) 255 else 0
            pixels[i] = (grainAlpha shl 24) or (gray shl 16) or (gray shl 8) or gray
        }
        val bmp = android.graphics.Bitmap.createBitmap(
            pixels,
            TILE_SIZE,
            TILE_SIZE,
            android.graphics.Bitmap.Config.ARGB_8888,
        )
        return bmp.asImageBitmap()
    }
}

/**
 * Monitors frame intervals while modal blur is active and permanently degrades behind-sheet blur
 * to pure frosted tint for the session if sustained slow frames occur on low-end GPUs.
 */
@Stable
class FluentBlurJankGuard {
    var isJankFallbackActive by mutableStateOf(false)
        private set

    private var consecutiveSlowFrames = 0

    fun recordFrameDeltaMs(deltaMs: Float) {
        if (isJankFallbackActive) return
        if (deltaMs > SLOW_FRAME_THRESHOLD_MS) {
            consecutiveSlowFrames++
            if (consecutiveSlowFrames >= CONSECUTIVE_SLOW_FRAMES_TO_FALLBACK) {
                isJankFallbackActive = true
            }
        } else {
            consecutiveSlowFrames = 0
        }
    }

    companion object {
        const val SLOW_FRAME_THRESHOLD_MS = 32f
        const val CONSECUTIVE_SLOW_FRAMES_TO_FALLBACK = 6
    }
}

@Composable
fun rememberFluentBlurJankGuard(isBlurring: Boolean): FluentBlurJankGuard {
    val guard = remember { FluentBlurJankGuard() }

    LaunchedEffect(isBlurring, guard.isJankFallbackActive) {
        if (!isBlurring || guard.isJankFallbackActive || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return@LaunchedEffect
        }
        var lastNanos = -1L
        while (!guard.isJankFallbackActive) {
            withFrameNanos { frameNanos ->
                if (lastNanos >= 0L) {
                    val deltaMs = (frameNanos - lastNanos) / 1_000_000f
                    guard.recordFrameDeltaMs(deltaMs)
                }
                lastNanos = frameNanos
            }
        }
    }

    return guard
}

/**
 * Applies Fluent Acrylic/Mica translucent surface styling ONLY to a background layer behind content
 * (never blurring child text or icons). Includes tint + scene color wash + 128x128 noise tile + 1dp light rim.
 */
fun Modifier.fluentSurface(
    palette: ResolvedScenePalette,
    shape: Shape,
    variant: FluentSurfaceVariant = FluentSurfaceVariant.ACRYLIC_CARD,
    alphaOverride: Float? = null,
): Modifier = drawWithCache {
    val baseAlpha = when (variant) {
        FluentSurfaceVariant.ACRYLIC_CARD -> alphaOverride ?: palette.cardAlpha
        FluentSurfaceVariant.ACRYLIC_SHEET -> alphaOverride ?: maxOf(palette.cardAlpha, 0.94f)
        FluentSurfaceVariant.MICA_SHEET -> alphaOverride ?: 0.97f
    }.coerceIn(0f, 1f)

    val baseColor = Color(palette.cardSurfaceArgb).copy(alpha = baseAlpha)
    val sceneTint = Color(palette.skyMidArgb).copy(
        alpha = when (variant) {
            FluentSurfaceVariant.ACRYLIC_CARD -> 0.06f
            FluentSurfaceVariant.ACRYLIC_SHEET -> 0.05f
            FluentSurfaceVariant.MICA_SHEET -> 0.05f
        },
    )
    val orbTint = Color(palette.orbPrimaryArgb).copy(
        alpha = when (variant) {
            FluentSurfaceVariant.ACRYLIC_CARD -> 0.045f
            FluentSurfaceVariant.ACRYLIC_SHEET -> 0.03f
            FluentSurfaceVariant.MICA_SHEET -> 0.025f
        },
    )
    val noiseBrush = FluentNoiseTileCache.brushForScene(isLight = palette.isLight)
    val outline = shape.createOutline(size, layoutDirection, this)
    val topRimColor = if (palette.isLight) {
        Color.White.copy(alpha = 0.62f)
    } else {
        Color(palette.orbPrimaryCoreArgb).copy(alpha = 0.28f)
    }
    val bottomRimColor = Color(palette.secondaryInkArgb).copy(alpha = 0.16f)
    val rimBrush = Brush.verticalGradient(
        0.0f to topRimColor,
        0.35f to Color(palette.secondaryInkArgb).copy(alpha = 0.20f),
        1.0f to bottomRimColor,
    )
    val rimStroke = Stroke(width = 1.dp.toPx())

    onDrawWithContent {
        if (size.width > 0f && size.height > 0f) {
            drawOutline(outline = outline, color = baseColor)
            drawOutline(outline = outline, color = sceneTint)
            drawOutline(
                outline = outline,
                color = orbTint,
                blendMode = if (palette.isLight) BlendMode.SrcOver else BlendMode.Screen,
            )
            drawOutline(outline = outline, brush = noiseBrush)
        }
        drawContent()
        if (size.width > 0f && size.height > 0f) {
            drawOutline(
                outline = outline,
                brush = rimBrush,
                style = rimStroke,
            )
        }
    }
}

/**
 * Applies API 31+ RenderEffect background blur ONLY to the behind-sheet Home layer while modals are open.
 * Safely degrades to a no-op on API 26-30, reduced motion, LightMotion.OFF, or active [FluentBlurJankGuard].
 */
fun Modifier.fluentBehindSheetBlur(
    blurProgress: () -> Float,
    animationsEnabled: Boolean,
    lightMotion: LightMotion,
    jankGuard: FluentBlurJankGuard? = null,
    maxRadiusPx: Float = 18f,
): Modifier = graphicsLayer {
    val progress = blurProgress().coerceIn(0f, 1f)
    val radius = progress * maxRadiusPx.coerceIn(0f, 18f)
    val allowBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        animationsEnabled &&
        lightMotion != LightMotion.OFF &&
        jankGuard?.isJankFallbackActive != true &&
        radius > 0.5f

    if (allowBlur) {
        Api31RenderEffectHelper.setBlur(this, radius)
    } else {
        renderEffect = null
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private object Api31RenderEffectHelper {
    fun setBlur(scope: GraphicsLayerScope, radiusPx: Float) {
        scope.renderEffect = AndroidRenderEffect
            .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
            .asComposeRenderEffect()
    }
}
