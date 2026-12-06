package jp.featlis.madoiro.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.color.ScenePaletteResolver
import jp.featlis.madoiro.domain.model.AppearanceSettings

val MadoiroMotionEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

val LocalMadoiroPalette = compositionLocalOf {
    ScenePaletteResolver.resolve(
        minuteOfDay = 480,
        settings = AppearanceSettings(),
    )
}

@Composable
fun MadoiroTheme(
    palette: ResolvedScenePalette,
    content: @Composable () -> Unit,
) {
    val accent = Color(palette.accentArgb)
    val onAccent = Color(palette.onAccentArgb)
    val cardSurface = Color(palette.cardSurfaceArgb)
    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val skyBase = Color(palette.skyMidArgb)

    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = secondaryInk,
            onSecondary = cardSurface,
            background = skyBase,
            onBackground = Color(palette.clockInkArgb),
            surface = cardSurface,
            onSurface = bodyInk,
            surfaceVariant = Color(palette.skyHorizonArgb),
            onSurfaceVariant = secondaryInk,
            outline = secondaryInk.copy(alpha = 0.35f),
        )
    } else {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            secondary = secondaryInk,
            onSecondary = cardSurface,
            background = skyBase,
            onBackground = Color(palette.clockInkArgb),
            surface = cardSurface,
            onSurface = bodyInk,
            surfaceVariant = Color(palette.skyMidArgb),
            onSurfaceVariant = secondaryInk,
            outline = secondaryInk.copy(alpha = 0.35f),
        )
    }

    CompositionLocalProvider(LocalMadoiroPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MadoiroTypography,
            shapes = MadoiroShapes,
            content = content,
        )
    }
}
