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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

    val initialBrightness = settings.wallpaperBrightness
        .let { if (it.isFinite()) it.coerceIn(-0.50f, 0.50f) else 0f }
    val initialOpacity = settings.wallpaperOverlayOpacity
        .let { if (it.isFinite()) it.coerceIn(0f, 1f) else 0.50f }

    var localBrightness by remember(settings.wallpaperBrightness) { mutableFloatStateOf(initialBrightness) }
    var localOpacity by remember(settings.wallpaperOverlayOpacity) { mutableFloatStateOf(initialOpacity) }

    val brightnessPct = (localBrightness * 100f).roundToInt()
    val brightnessLabel = if (brightnessPct > 0) "+$brightnessPct%" else "$brightnessPct%"
    val opacityPct = (localOpacity * 100f).roundToInt()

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
                text = "背景の明暗",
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
            value = localBrightness,
            onValueChange = { localBrightness = it.coerceIn(-0.50f, 0.50f) },
            onValueChangeFinished = { onSelectWallpaperBrightness(localBrightness) },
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "時間帯オーバーレイの濃さ",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = bodyInk,
                )
                Text(
                    text = "0%: そのまま 〜 100%: 濃く",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryInk,
                )
            }
            Text(
                text = "$opacityPct%",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = secondaryInk,
            )
        }
        Slider(
            value = localOpacity,
            onValueChange = { localOpacity = it.coerceIn(0f, 1f) },
            onValueChangeFinished = { onSelectWallpaperOverlayOpacity(localOpacity) },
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
        Text(
            text = "0% に近づけると壁紙が鮮明になりますが、文字が見えにくくなる場合があります",
            style = MaterialTheme.typography.bodySmall,
            color = secondaryInk,
        )

        OutlinedButton(
            onClick = {
                localBrightness = 0f
                localOpacity = 0.50f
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
