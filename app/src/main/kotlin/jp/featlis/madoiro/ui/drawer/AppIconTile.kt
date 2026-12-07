package jp.featlis.madoiro.ui.drawer

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.featlis.madoiro.data.icon.AppIconCache
import jp.featlis.madoiro.data.icon.AppIconLoader
import jp.featlis.madoiro.data.icon.IconCacheKey
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AppEntry
import jp.featlis.madoiro.ui.light.coloredGlowShadow
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens

/**
 * 44dp app icon tile with 2-layer inner glow and colored shadow, backed by [AppIconCache].
 */
@Composable
fun AppIconTile(
    app: AppEntry,
    palette: ResolvedScenePalette,
    monochromeIcons: Boolean,
    iconCache: AppIconCache?,
    iconLoader: AppIconLoader?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val context = LocalContext.current
    val densityDpi = context.resources.displayMetrics.densityDpi
    val resolvedTintArgb = if (monochromeIcons) {
        AppIconLoader.resolveMonochromeTintArgb(palette.isLight)
    } else {
        0
    }

    val cacheKey = remember(
        app.appKey,
        densityDpi,
        monochromeIcons,
        resolvedTintArgb,
    ) {
        IconCacheKey(
            packageName = app.appKey.packageName,
            className = app.appKey.className,
            userSerialNumber = app.appKey.userSerialNumber,
            densityDpi = densityDpi,
            isMonochrome = monochromeIcons,
            resolvedTintArgb = resolvedTintArgb,
        )
    }

    var bitmap by remember(cacheKey) {
        mutableStateOf<Bitmap?>(iconCache?.getIfCached(cacheKey))
    }

    LaunchedEffect(cacheKey, iconCache, iconLoader) {
        if (bitmap == null && iconCache != null && iconLoader != null) {
            bitmap = iconCache.getOrLoad(cacheKey) {
                iconLoader.loadIconBitmap(cacheKey)
            }
        }
    }

    val shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner)
    val tileSurface = if (monochromeIcons) {
        if (palette.isLight) {
            Color(0xFFF6F6F6).copy(alpha = 0.92f)
        } else {
            Color(0xFF161616).copy(alpha = 0.82f)
        }
    } else {
        Color(palette.cardSurfaceArgb).copy(alpha = 0.86f)
    }
    val tileBorderColor = if (monochromeIcons) {
        if (palette.isLight) {
            Color(0xFF141414).copy(alpha = 0.16f)
        } else {
            Color(0xFFF5F5F5).copy(alpha = 0.18f)
        }
    } else {
        Color(palette.secondaryInkArgb).copy(alpha = 0.20f)
    }
    val accent = Color(palette.accentArgb)
    val orbGlow = Color(palette.orbPrimaryArgb)
    val highlightAlpha = if (palette.isLight) 0.55f else 0.18f

    val tileDecorator = if (monochromeIcons) {
        Modifier
            .clip(shape)
            .background(tileSurface)
    } else {
        Modifier
            .coloredGlowShadow(
                glowColor = orbGlow.copy(alpha = 0.22f),
                cornerRadius = MadoiroShapeTokens.TileCorner,
                elevation = 4.dp,
            )
            .clip(shape)
            .background(tileSurface)
            .drawBehind {
                // Layer 1: top-edge highlight
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = highlightAlpha),
                        0.32f to Color.Transparent,
                    ),
                    cornerRadius = CornerRadius(MadoiroShapeTokens.TileCorner.toPx()),
                )
                // Layer 2: diagonal corner radial glow
                drawRoundRect(
                    brush = Brush.radialGradient(
                        0.0f to accent.copy(alpha = 0.20f),
                        1.0f to Color.Transparent,
                        center = Offset(this.size.width * 0.15f, this.size.height * 0.15f),
                        radius = this.size.maxDimension * 0.9f,
                    ),
                    cornerRadius = CornerRadius(MadoiroShapeTokens.TileCorner.toPx()),
                )
            }
    }

    Box(
        modifier = modifier
            .size(size)
            .then(tileDecorator)
            .border(
                width = 1.dp,
                color = tileBorderColor,
                shape = shape,
            )
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        val imageBitmap = remember(loaded) { loaded?.asImageBitmap() }
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            val monogram = app.label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            Text(
                text = monogram,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = if (monochromeIcons) Color(resolvedTintArgb) else Color(palette.bodyInkArgb),
                maxLines = 1,
            )
        }
    }
}
