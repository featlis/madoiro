package jp.featlis.madoiro.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import jp.featlis.madoiro.domain.model.WeatherIconKind

object MadoiroIcons {

    val WindowIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "WindowIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            ) {
                // Outer rounded window frame
                moveTo(5f, 3f)
                horizontalLineTo(19f)
                arcToRelative(2f, 2f, 0f, false, true, 2f, 2f)
                verticalLineTo(19f)
                arcToRelative(2f, 2f, 0f, false, true, -2f, 2f)
                horizontalLineTo(5f)
                arcToRelative(2f, 2f, 0f, false, true, -2f, -2f)
                verticalLineTo(5f)
                arcToRelative(2f, 2f, 0f, false, true, 2f, -2f)
                close()
                // Inner upper pane cutout
                moveTo(5f, 5f)
                verticalLineTo(13.5f)
                horizontalLineTo(19f)
                verticalLineTo(5f)
                horizontalLineTo(5f)
                close()
                // Inner lower sea pane cutout
                moveTo(5f, 15.5f)
                verticalLineTo(19f)
                horizontalLineTo(19f)
                verticalLineTo(15.5f)
                horizontalLineTo(5f)
                close()
            }
            // Sun circle in upper pane
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 7.2f)
                arcToRelative(1.8f, 1.8f, 0f, true, false, 0f, 3.6f)
                arcToRelative(1.8f, 1.8f, 0f, true, false, 0f, -3.6f)
                close()
            }
        }.build()
    }

    val TuneIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "TuneIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                // Top track + knob
                moveTo(3f, 7f)
                horizontalLineTo(9f)
                verticalLineTo(9f)
                horizontalLineTo(3f)
                close()
                moveTo(13f, 7f)
                horizontalLineTo(21f)
                verticalLineTo(9f)
                horizontalLineTo(13f)
                close()
                moveTo(11f, 5.5f)
                arcToRelative(2.5f, 2.5f, 0f, true, false, 0f, 5f)
                arcToRelative(2.5f, 2.5f, 0f, true, false, 0f, -5f)
                close()
                // Middle track + knob
                moveTo(3f, 15f)
                horizontalLineTo(13f)
                verticalLineTo(17f)
                horizontalLineTo(3f)
                close()
                moveTo(17f, 15f)
                horizontalLineTo(21f)
                verticalLineTo(17f)
                horizontalLineTo(17f)
                close()
                moveTo(15f, 13.5f)
                arcToRelative(2.5f, 2.5f, 0f, true, false, 0f, 5f)
                arcToRelative(2.5f, 2.5f, 0f, true, false, 0f, -5f)
                close()
            }
        }.build()
    }

    val SearchIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "SearchIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            ) {
                moveTo(10.5f, 4f)
                arcToRelative(6.5f, 6.5f, 0f, true, false, 4.18f, 11.48f)
                lineTo(19.24f, 20.04f)
                lineTo(20.66f, 18.62f)
                lineTo(16.1f, 14.06f)
                arcTo(6.5f, 6.5f, 0f, false, false, 10.5f, 4f)
                close()
                moveTo(6f, 10.5f)
                arcToRelative(4.5f, 4.5f, 0f, true, true, 9f, 0f)
                arcToRelative(4.5f, 4.5f, 0f, true, true, -9f, 0f)
                close()
            }
        }.build()
    }

    val PlusIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "PlusIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(11f, 5f)
                horizontalLineTo(13f)
                verticalLineTo(11f)
                horizontalLineTo(19f)
                verticalLineTo(13f)
                horizontalLineTo(13f)
                verticalLineTo(19f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(5f)
                verticalLineTo(11f)
                horizontalLineTo(11f)
                close()
            }
        }.build()
    }

    val ShieldIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "ShieldIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd,
            ) {
                moveTo(12f, 2.5f)
                lineTo(4.5f, 5.8f)
                verticalLineTo(11.4f)
                curveTo(4.5f, 16.3f, 7.7f, 20.7f, 12f, 22f)
                curveTo(16.3f, 20.7f, 19.5f, 16.3f, 19.5f, 11.4f)
                verticalLineTo(5.8f)
                lineTo(12f, 2.5f)
                close()
                moveTo(12f, 4.7f)
                lineTo(17.5f, 7.1f)
                verticalLineTo(11.4f)
                curveTo(17.5f, 15.2f, 15.1f, 18.7f, 12f, 19.8f)
                curveTo(8.9f, 18.7f, 6.5f, 15.2f, 6.5f, 11.4f)
                verticalLineTo(7.1f)
                lineTo(12f, 4.7f)
                close()
            }
        }.build()
    }

    val AmbientMoonIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "AmbientMoonIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(13.6f, 3.2f)
                arcToRelative(8.8f, 8.8f, 0f, true, false, 7.2f, 13.8f)
                arcToRelative(7.2f, 7.2f, 0f, false, true, -7.2f, -13.8f)
                close()
            }
        }.build()
    }

    val CloseIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "CloseIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(18.3f, 5.71f)
                lineTo(16.89f, 4.3f)
                lineTo(12f, 9.18f)
                lineTo(7.11f, 4.3f)
                lineTo(5.7f, 5.71f)
                lineTo(10.59f, 10.6f)
                lineTo(5.7f, 15.49f)
                lineTo(7.11f, 16.9f)
                lineTo(12f, 12.01f)
                lineTo(16.89f, 16.9f)
                lineTo(18.3f, 15.49f)
                lineTo(13.41f, 10.6f)
                close()
            }
        }.build()
    }

    val BackArrowIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "BackArrowIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(19f, 11f)
                horizontalLineTo(7.83f)
                lineTo(12.71f, 6.12f)
                lineTo(11.3f, 4.71f)
                lineTo(4.0f, 12.0f)
                lineTo(11.3f, 19.29f)
                lineTo(12.71f, 17.88f)
                lineTo(7.83f, 13f)
                horizontalLineTo(19f)
                close()
            }
        }.build()
    }

    val ListViewIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "ListViewIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(4f, 6f)
                horizontalLineTo(20f)
                verticalLineTo(8f)
                horizontalLineTo(4f)
                close()
                moveTo(4f, 11f)
                horizontalLineTo(20f)
                verticalLineTo(13f)
                horizontalLineTo(4f)
                close()
                moveTo(4f, 16f)
                horizontalLineTo(20f)
                verticalLineTo(18f)
                horizontalLineTo(4f)
                close()
            }
        }.build()
    }

    val GridViewIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "GridViewIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(4f, 4f)
                horizontalLineTo(10.5f)
                verticalLineTo(10.5f)
                horizontalLineTo(4f)
                close()
                moveTo(13.5f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(10.5f)
                horizontalLineTo(13.5f)
                close()
                moveTo(4f, 13.5f)
                horizontalLineTo(10.5f)
                verticalLineTo(20f)
                horizontalLineTo(4f)
                close()
                moveTo(13.5f, 13.5f)
                horizontalLineTo(20f)
                verticalLineTo(20f)
                horizontalLineTo(13.5f)
                close()
            }
        }.build()
    }

    val DragHandleIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "DragHandleIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(5f, 9f)
                horizontalLineTo(19f)
                verticalLineTo(11f)
                horizontalLineTo(5f)
                close()
                moveTo(5f, 13f)
                horizontalLineTo(19f)
                verticalLineTo(15f)
                horizontalLineTo(5f)
                close()
            }
        }.build()
    }

    val WeatherSunIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "WeatherSunIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                // Core sun disc
                moveTo(12f, 7.5f)
                arcToRelative(4.5f, 4.5f, 0f, true, false, 0f, 9f)
                arcToRelative(4.5f, 4.5f, 0f, true, false, 0f, -9f)
                close()
                // 4 cardinal + 4 diagonal geometric rays
                moveTo(11.2f, 2.5f)
                horizontalLineTo(12.8f)
                verticalLineTo(5.2f)
                horizontalLineTo(11.2f)
                close()
                moveTo(11.2f, 18.8f)
                horizontalLineTo(12.8f)
                verticalLineTo(21.5f)
                horizontalLineTo(11.2f)
                close()
                moveTo(2.5f, 11.2f)
                horizontalLineTo(5.2f)
                verticalLineTo(12.8f)
                horizontalLineTo(2.5f)
                close()
                moveTo(18.8f, 11.2f)
                horizontalLineTo(21.5f)
                verticalLineTo(12.8f)
                horizontalLineTo(18.8f)
                close()
                moveTo(5.2f, 6.3f)
                lineTo(6.3f, 5.2f)
                lineTo(8.1f, 7.0f)
                lineTo(7.0f, 8.1f)
                close()
                moveTo(15.9f, 17.0f)
                lineTo(17.0f, 15.9f)
                lineTo(18.8f, 17.7f)
                lineTo(17.7f, 18.8f)
                close()
                moveTo(17.7f, 5.2f)
                lineTo(18.8f, 6.3f)
                lineTo(17.0f, 8.1f)
                lineTo(15.9f, 7.0f)
                close()
                moveTo(7.0f, 15.9f)
                lineTo(8.1f, 17.0f)
                lineTo(6.3f, 18.8f)
                lineTo(5.2f, 17.7f)
                close()
            }
        }.build()
    }

    val WeatherPartlyCloudyIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "WeatherPartlyCloudyIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Small sun upper-left
            path(fill = SolidColor(Color.Black)) {
                moveTo(9f, 5.5f)
                arcToRelative(3.2f, 3.2f, 0f, true, false, 0f, 6.4f)
                arcToRelative(3.2f, 3.2f, 0f, true, false, 0f, -6.4f)
                close()
            }
            // Calm cloud lower-right
            path(fill = SolidColor(Color.Black)) {
                moveTo(8.5f, 18.5f)
                horizontalLineTo(18.0f)
                arcToRelative(3.0f, 3.0f, 0f, false, false, 0.4f, -5.97f)
                arcToRelative(4.2f, 4.2f, 0f, false, false, -8.0f, -0.73f)
                arcToRelative(3.3f, 3.3f, 0f, false, false, -1.9f, 6.7f)
                close()
            }
        }.build()
    }

    val WeatherCloudyIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "WeatherCloudyIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7.2f, 18.0f)
                horizontalLineTo(17.5f)
                arcToRelative(3.5f, 3.5f, 0f, false, false, 0.5f, -6.96f)
                arcToRelative(5.0f, 5.0f, 0f, false, false, -9.6f, -1.14f)
                arcToRelative(4.0f, 4.0f, 0f, false, false, -1.2f, 8.1f)
                close()
            }
        }.build()
    }

    val WeatherRainIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "WeatherRainIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                // Cloud
                moveTo(7.2f, 14.5f)
                horizontalLineTo(17.5f)
                arcToRelative(3.2f, 3.2f, 0f, false, false, 0.45f, -6.36f)
                arcToRelative(4.6f, 4.6f, 0f, false, false, -8.95f, -1.0f)
                arcToRelative(3.7f, 3.7f, 0f, false, false, -1.8f, 7.36f)
                close()
                // Three slanted rain drops
                moveTo(8.2f, 16.5f)
                lineTo(9.7f, 16.5f)
                lineTo(8.5f, 20.5f)
                lineTo(7.0f, 20.5f)
                close()
                moveTo(12.2f, 16.5f)
                lineTo(13.7f, 16.5f)
                lineTo(12.5f, 20.5f)
                lineTo(11.0f, 20.5f)
                close()
                moveTo(16.2f, 16.5f)
                lineTo(17.7f, 16.5f)
                lineTo(16.5f, 20.5f)
                lineTo(15.0f, 20.5f)
                close()
            }
        }.build()
    }

    val WeatherSnowIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "WeatherSnowIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                // Cloud
                moveTo(7.2f, 14.5f)
                horizontalLineTo(17.5f)
                arcToRelative(3.2f, 3.2f, 0f, false, false, 0.45f, -6.36f)
                arcToRelative(4.6f, 4.6f, 0f, false, false, -8.95f, -1.0f)
                arcToRelative(3.7f, 3.7f, 0f, false, false, -1.8f, 7.36f)
                close()
                // Three geometric diamond flakes
                moveTo(8.5f, 16.8f)
                lineTo(9.8f, 18.3f)
                lineTo(8.5f, 19.8f)
                lineTo(7.2f, 18.3f)
                close()
                moveTo(12.5f, 16.8f)
                lineTo(13.8f, 18.3f)
                lineTo(12.5f, 19.8f)
                lineTo(11.2f, 18.3f)
                close()
                moveTo(16.5f, 16.8f)
                lineTo(17.8f, 18.3f)
                lineTo(16.5f, 19.8f)
                lineTo(15.2f, 18.3f)
                close()
            }
        }.build()
    }

    val WeatherStormIcon: ImageVector by lazy {
        ImageVector.Builder(
            name = "WeatherStormIcon",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                // Cloud
                moveTo(7.2f, 14.0f)
                horizontalLineTo(17.5f)
                arcToRelative(3.2f, 3.2f, 0f, false, false, 0.45f, -6.36f)
                arcToRelative(4.6f, 4.6f, 0f, false, false, -8.95f, -1.0f)
                arcToRelative(3.7f, 3.7f, 0f, false, false, -1.8f, 7.36f)
                close()
                // Geometric bolt
                moveTo(12.8f, 14.5f)
                lineTo(9.8f, 18.5f)
                horizontalLineTo(12.2f)
                lineTo(11.2f, 21.5f)
                lineTo(15.2f, 17.0f)
                horizontalLineTo(12.7f)
                close()
            }
        }.build()
    }

    fun weatherIcon(kind: WeatherIconKind): ImageVector = when (kind) {
        WeatherIconKind.CLEAR -> WeatherSunIcon
        WeatherIconKind.PARTLY_CLOUDY -> WeatherPartlyCloudyIcon
        WeatherIconKind.CLOUDY -> WeatherCloudyIcon
        WeatherIconKind.RAIN -> WeatherRainIcon
        WeatherIconKind.SNOW -> WeatherSnowIcon
        WeatherIconKind.STORM -> WeatherStormIcon
    }
}
