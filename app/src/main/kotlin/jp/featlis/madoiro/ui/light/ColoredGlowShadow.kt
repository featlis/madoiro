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
        this.shadow(
            elevation = elevation,
            shape = RoundedCornerShape(cornerRadius),
            clip = false,
            ambientColor = glowColor,
            spotColor = glowColor,
        )
    } else {
        this.drawBehind {
            val baseAlpha = (glowColor.alpha * 0.24f).coerceIn(0f, 0.35f)
            val radiusPx = cornerRadius.toPx()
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
