package jp.featlis.madoiro.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.color.ResolvedScenePalette
import jp.featlis.madoiro.domain.model.AppearanceSettings
import jp.featlis.madoiro.domain.model.BackgroundStyle
import jp.featlis.madoiro.domain.model.LightColorMode
import jp.featlis.madoiro.ui.theme.MadoiroShapeTokens
import kotlin.math.roundToInt

internal val LIGHT_COLOR_MODE_OPTIONS: List<Pair<LightColorMode, String>> = listOf(
    LightColorMode.TIME_SCENE to "時間帯に合わせる",
    LightColorMode.FIXED_PRISM to "プリズム",
    LightColorMode.FIXED_MORNING to "朝光",
    LightColorMode.FIXED_SEA to "海光",
    LightColorMode.FIXED_EVENING to "夕光",
    LightColorMode.FIXED_NIGHT to "夜光",
)

internal val AMBIENT_CLOCK_EMPHASIS_OPTIONS: List<Pair<Boolean, String>> = listOf(
    true to "強調表示",
    false to "控えめ",
)

/**
 * Shared WALLPAPER_PHOTO adjustment sliders and reset action for ControlSheet and SettingsScreen.
 * Hidden automatically when BackgroundStyle is BEPPU_BAY.
 */
@Composable
internal fun WallpaperAdjustmentControls(
    palette: ResolvedScenePalette,
    settings: AppearanceSettings,
    onSelectWallpaperBrightness: (Float) -> Unit,
    onSelectWallpaperOverlayOpacity: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (settings.backgroundStyle != BackgroundStyle.WALLPAPER_PHOTO) return

    val bodyInk = Color(palette.bodyInkArgb)
    val secondaryInk = Color(palette.secondaryInkArgb)
    val accent = Color(palette.accentArgb)
    val brightnessPct = (settings.wallpaperBrightness.coerceIn(-0.50f, 0.50f) * 100f).roundToInt()
    val brightnessLabel = if (brightnessPct > 0) "+$brightnessPct%" else "$brightnessPct%"
    val opacityPct = (settings.wallpaperOverlayOpacity.coerceIn(0f, 1f) * 100f).roundToInt()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wallpaper_adjustment_controls"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "壁紙の明るさ",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = bodyInk,
            )
            Text(
                text = brightnessLabel,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = secondaryInk,
            )
        }
        Slider(
            value = settings.wallpaperBrightness.coerceIn(-0.50f, 0.50f),
            onValueChange = onSelectWallpaperBrightness,
            valueRange = -0.50f..0.50f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = secondaryInk.copy(alpha = 0.28f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("slider_wallpaper_brightness"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "時間帯オーバーレイの濃さ",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = bodyInk,
            )
            Text(
                text = "$opacityPct%",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = secondaryInk,
            )
        }
        Slider(
            value = settings.wallpaperOverlayOpacity.coerceIn(0f, 1f),
            onValueChange = onSelectWallpaperOverlayOpacity,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = secondaryInk.copy(alpha = 0.28f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("slider_wallpaper_overlay_opacity"),
        )

        OutlinedButton(
            onClick = {
                onSelectWallpaperBrightness(0f)
                onSelectWallpaperOverlayOpacity(0.50f)
            },
            shape = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
            border = BorderStroke(1.dp, secondaryInk.copy(alpha = 0.35f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = bodyInk),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("button_wallpaper_reset"),
        ) {
            Text(
                text = "標準に戻す",
                fontWeight = FontWeight.Normal,
            )
        }
    }
}
