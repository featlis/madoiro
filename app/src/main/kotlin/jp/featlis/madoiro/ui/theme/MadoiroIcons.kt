package jp.featlis.madoiro.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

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
}
