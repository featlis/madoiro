package jp.featlis.madoiro.ui.light

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun Modifier.coloredGlowShadow(
    glowColor: Color,
    cornerRadius: Dp,
    elevation: Dp = 8.dp,
): Modifier {
    if (elevation <= 0.dp || glowColor.alpha <= 0.001f) return this

    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val shape = RoundedCornerShape(cornerRadius)
        val ambientShadow = Color.Black.copy(alpha = (glowColor.alpha * 0.65f).coerceIn(0.08f, 0.24f))
        this
            .shadow(
                elevation = (elevation * 0.55f).coerceAtLeast(2.dp),
                shape = shape,
                clip = false,
                ambientColor = ambientShadow,
                spotColor = ambientShadow,
            )
            .shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = glowColor,
                spotColor = glowColor,
            )
    } else {
        this.drawBehind {
            val baseAlpha = (glowColor.alpha * 0.26f).coerceIn(0f, 0.38f)
            val radiusPx = cornerRadius.toPx()
            val ambientSpread = elevation.toPx() * 0.45f
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.14f),
                topLeft = Offset(-ambientSpread * 0.35f, ambientSpread * 0.25f),
                size = Size(size.width + ambientSpread * 0.7f, size.height + ambientSpread * 0.7f),
                cornerRadius = CornerRadius(radiusPx + ambientSpread * 0.35f, radiusPx + ambientSpread * 0.35f),
            )
            val layers = 3
            for (layer in layers downTo 1) {
                val spread = (elevation.toPx() * 0.35f * layer)
                val layerAlpha = baseAlpha / (layer * 1.4f)
                drawRoundRect(
                    color = glowColor.copy(alpha = layerAlpha),
                    topLeft = Offset(-spread * 0.5f, -spread * 0.25f),
                    size = Size(size.width + spread, size.height + spread),
                    cornerRadius = CornerRadius(radiusPx + spread * 0.5f, radiusPx + spread * 0.5f),
                )
            }
        }
    }
}
