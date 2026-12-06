package jp.featlis.madoiro.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object MadoiroShapeTokens {
    val OuterCorner = 24.dp
    val CardCorner = 16.dp
    val TileCorner = 12.dp
}

val MadoiroShapes = Shapes(
    small = RoundedCornerShape(MadoiroShapeTokens.TileCorner),
    medium = RoundedCornerShape(MadoiroShapeTokens.CardCorner),
    large = RoundedCornerShape(MadoiroShapeTokens.OuterCorner),
    extraLarge = RoundedCornerShape(MadoiroShapeTokens.OuterCorner),
)
