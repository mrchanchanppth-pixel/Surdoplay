package com.surdoplay.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Ultra-lightweight vector icons replacing androidx.compose.material:material-icons-extended
 * to dramatically shrink APK size and speed up CI compilation.
 */
object SurdoIcons {

    private inline fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(block).build()

    val ArrowLeft: ImageVector by lazy {
        icon("ArrowLeft") {
            path(fill = SolidColor(Color.White)) {
                moveTo(15.41f, 16.59f)
                lineTo(10.83f, 12f)
                lineTo(15.41f, 7.41f)
                lineTo(14f, 6f)
                lineTo(8f, 12f)
                lineTo(14f, 18f)
                close()
            }
        }
    }

    val ArrowDown: ImageVector by lazy {
        icon("ArrowDown") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7.41f, 8.59f)
                lineTo(12f, 13.17f)
                lineTo(16.59f, 8.59f)
                lineTo(18f, 10f)
                lineTo(12f, 16f)
                lineTo(6f, 10f)
                close()
            }
        }
    }

    val Piano: ImageVector by lazy {
        icon("Piano") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                // Outer keyboard frame
                moveTo(4f, 4f)
                horizontalLineTo(20f)
                curveTo(21.1f, 4f, 22f, 4.9f, 22f, 6f)
                verticalLineTo(18f)
                curveTo(22f, 19.1f, 21.1f, 20f, 20f, 20f)
                horizontalLineTo(4f)
                curveTo(2.9f, 20f, 2f, 19.1f, 2f, 18f)
                verticalLineTo(6f)
                curveTo(2f, 4.9f, 2.9f, 4f, 4f, 4f)
                close()
                // Left white key cutout
                moveTo(4f, 6f)
                verticalLineTo(18f)
                horizontalLineTo(8.5f)
                verticalLineTo(13.5f)
                horizontalLineTo(7f)
                verticalLineTo(6f)
                close()
                // Center white key cutout
                moveTo(10.25f, 13.5f)
                verticalLineTo(18f)
                horizontalLineTo(13.75f)
                verticalLineTo(13.5f)
                horizontalLineTo(12.5f)
                verticalLineTo(6f)
                horizontalLineTo(11.5f)
                verticalLineTo(13.5f)
                close()
                // Right white key cutout
                moveTo(15.5f, 13.5f)
                verticalLineTo(18f)
                horizontalLineTo(20f)
                verticalLineTo(6f)
                horizontalLineTo(17f)
                verticalLineTo(13.5f)
                close()
            }
        }
    }

    val GraphicEq: ImageVector by lazy {
        icon("GraphicEq") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 18f); horizontalLineTo(9f); verticalLineTo(6f); horizontalLineTo(7f); close()
                moveTo(11f, 22f); horizontalLineTo(13f); verticalLineTo(2f); horizontalLineTo(11f); close()
                moveTo(3f, 14f); horizontalLineTo(5f); verticalLineTo(10f); horizontalLineTo(3f); close()
                moveTo(15f, 18f); horizontalLineTo(17f); verticalLineTo(6f); horizontalLineTo(15f); close()
                moveTo(19f, 14f); horizontalLineTo(21f); verticalLineTo(10f); horizontalLineTo(19f); close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        icon("Settings") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(19.14f, 12.94f)
                curveTo(19.18f, 12.64f, 19.2f, 12.33f, 19.2f, 12f)
                curveTo(19.2f, 11.67f, 19.18f, 11.36f, 19.14f, 11.06f)
                lineTo(21.16f, 9.48f)
                curveTo(21.34f, 9.34f, 21.39f, 9.07f, 21.28f, 8.87f)
                lineTo(19.36f, 5.55f)
                curveTo(19.24f, 5.33f, 18.99f, 5.26f, 18.77f, 5.33f)
                lineTo(16.38f, 6.29f)
                curveTo(15.88f, 5.91f, 15.35f, 5.59f, 14.76f, 5.35f)
                lineTo(14.4f, 2.81f)
                curveTo(14.36f, 2.57f, 14.16f, 2.4f, 13.92f, 2.4f)
                horizontalLineTo(10.08f)
                curveTo(9.84f, 2.4f, 9.65f, 2.57f, 9.61f, 2.81f)
                lineTo(9.25f, 5.35f)
                curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
                lineTo(5.24f, 5.33f)
                curveTo(5.02f, 5.25f, 4.77f, 5.33f, 4.65f, 5.55f)
                lineTo(2.74f, 8.87f)
                curveTo(2.62f, 9.08f, 2.66f, 9.34f, 2.86f, 9.48f)
                lineTo(4.88f, 11.06f)
                curveTo(4.84f, 11.36f, 4.8f, 11.69f, 4.8f, 12f)
                curveTo(4.8f, 12.31f, 4.82f, 12.64f, 4.86f, 12.94f)
                lineTo(2.84f, 14.52f)
                curveTo(2.66f, 14.66f, 2.61f, 14.93f, 2.72f, 15.13f)
                lineTo(4.64f, 18.45f)
                curveTo(4.76f, 18.67f, 5.01f, 18.74f, 5.23f, 18.67f)
                lineTo(7.62f, 17.71f)
                curveTo(8.12f, 18.09f, 8.65f, 18.41f, 9.24f, 18.65f)
                lineTo(9.6f, 21.19f)
                curveTo(9.65f, 21.43f, 9.84f, 21.6f, 10.08f, 21.6f)
                horizontalLineTo(13.92f)
                curveTo(14.16f, 21.6f, 14.36f, 21.43f, 14.39f, 21.19f)
                lineTo(14.75f, 18.65f)
                curveTo(15.34f, 18.41f, 15.88f, 18.09f, 16.37f, 17.71f)
                lineTo(18.76f, 18.67f)
                curveTo(18.98f, 18.75f, 19.23f, 18.67f, 19.35f, 18.45f)
                lineTo(21.27f, 15.13f)
                curveTo(21.39f, 14.91f, 21.34f, 14.66f, 21.15f, 14.52f)
                close()
                // Center hole
                moveTo(12f, 15.6f)
                curveTo(10.01f, 15.6f, 8.4f, 13.99f, 8.4f, 12f)
                curveTo(8.4f, 10.01f, 10.01f, 8.4f, 12f, 8.4f)
                curveTo(13.99f, 8.4f, 15.6f, 10.01f, 15.6f, 12f)
                curveTo(15.6f, 13.99f, 13.99f, 15.6f, 12f, 15.6f)
                close()
            }
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            path(fill = SolidColor(Color.White)) {
                moveTo(9f, 16.17f)
                lineTo(4.83f, 12f)
                lineTo(3.41f, 13.41f)
                lineTo(9f, 19f)
                lineTo(21f, 7f)
                lineTo(19.59f, 5.59f)
                close()
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        icon("CheckCircle") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
                curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
                curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
                close()
                moveTo(10f, 17f)
                lineTo(5f, 12f)
                lineTo(6.41f, 10.59f)
                lineTo(10f, 14.17f)
                lineTo(17.59f, 6.58f)
                lineTo(19f, 8f)
                close()
            }
        }
    }

    val VolumeDown: ImageVector by lazy {
        icon("VolumeDown") {
            path(fill = SolidColor(Color.White)) {
                moveTo(18.5f, 12f)
                curveTo(18.5f, 10.23f, 17.48f, 8.71f, 16f, 7.97f)
                verticalLineTo(16.02f)
                curveTo(17.48f, 15.29f, 18.5f, 13.77f, 18.5f, 12f)
                close()
                moveTo(5f, 9f)
                verticalLineTo(15f)
                horizontalLineTo(9f)
                lineTo(14f, 20f)
                verticalLineTo(4f)
                lineTo(9f, 9f)
                close()
            }
        }
    }

    val VolumeUp: ImageVector by lazy {
        icon("VolumeUp") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 9f)
                verticalLineTo(15f)
                horizontalLineTo(7f)
                lineTo(12f, 20f)
                verticalLineTo(4f)
                lineTo(7f, 9f)
                close()
                moveTo(16.5f, 12f)
                curveTo(16.5f, 10.23f, 15.48f, 8.71f, 14f, 7.97f)
                verticalLineTo(16.02f)
                curveTo(15.48f, 15.29f, 16.5f, 13.77f, 16.5f, 12f)
                close()
                moveTo(14f, 3.23f)
                verticalLineTo(5.29f)
                curveTo(16.89f, 6.15f, 19f, 8.83f, 19f, 12f)
                curveTo(19f, 15.17f, 16.89f, 17.85f, 14f, 18.71f)
                verticalLineTo(20.77f)
                curveTo(18.01f, 19.86f, 21f, 16.28f, 21f, 12f)
                curveTo(21f, 7.72f, 18.01f, 4.14f, 14f, 3.23f)
                close()
            }
        }
    }

    val Waves: ImageVector by lazy {
        icon("Waves") {
            path(fill = SolidColor(Color.White)) {
                moveTo(2f, 8.5f); curveTo(4.5f, 6.5f, 7.5f, 6.5f, 10f, 8.5f); curveTo(12.5f, 10.5f, 15.5f, 10.5f, 18f, 8.5f); curveTo(19.5f, 7.3f, 20.8f, 7.1f, 22f, 7.5f)
                verticalLineTo(9.5f); curveTo(20.8f, 9.1f, 19.5f, 9.3f, 18f, 10.5f); curveTo(15.5f, 12.5f, 12.5f, 12.5f, 10f, 10.5f); curveTo(7.5f, 8.5f, 4.5f, 8.5f, 2f, 10.5f); close()
                moveTo(2f, 14.5f); curveTo(4.5f, 12.5f, 7.5f, 12.5f, 10f, 14.5f); curveTo(12.5f, 16.5f, 15.5f, 16.5f, 18f, 14.5f); curveTo(19.5f, 13.3f, 20.8f, 13.1f, 22f, 13.5f)
                verticalLineTo(15.5f); curveTo(20.8f, 15.1f, 19.5f, 15.3f, 18f, 16.5f); curveTo(15.5f, 18.5f, 12.5f, 18.5f, 10f, 16.5f); curveTo(7.5f, 14.5f, 4.5f, 14.5f, 2f, 16.5f); close()
            }
        }
    }

    val CloudDownload: ImageVector by lazy {
        icon("CloudDownload") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(19.35f, 10.04f)
                curveTo(18.67f, 6.59f, 15.64f, 4f, 12f, 4f)
                curveTo(9.11f, 4f, 6.6f, 5.64f, 5.35f, 8.04f)
                curveTo(2.34f, 8.36f, 0f, 10.91f, 0f, 14f)
                curveTo(0f, 17.31f, 2.69f, 20f, 6f, 20f)
                horizontalLineTo(19f)
                curveTo(21.76f, 20f, 24f, 17.76f, 24f, 15f)
                curveTo(24f, 12.36f, 21.95f, 10.22f, 19.35f, 10.04f)
                close()
                moveTo(17f, 13f)
                lineTo(12f, 18f)
                lineTo(7f, 13f)
                horizontalLineTo(10f)
                verticalLineTo(9f)
                horizontalLineTo(14f)
                verticalLineTo(13f)
                close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            path(fill = SolidColor(Color.White)) {
                moveTo(17.65f, 6.35f)
                curveTo(16.2f, 4.9f, 14.21f, 4f, 12f, 4f)
                curveTo(7.58f, 4f, 4.01f, 7.58f, 4.01f, 12f)
                curveTo(4.01f, 16.42f, 7.58f, 20f, 12f, 20f)
                curveTo(15.73f, 20f, 18.84f, 17.45f, 19.73f, 14f)
                horizontalLineTo(17.65f)
                curveTo(16.83f, 16.33f, 14.61f, 18f, 12f, 18f)
                curveTo(8.69f, 18f, 6f, 15.31f, 6f, 12f)
                curveTo(6f, 8.69f, 8.69f, 6f, 12f, 6f)
                curveTo(13.66f, 6f, 15.14f, 6.69f, 16.22f, 7.78f)
                lineTo(13f, 11f)
                horizontalLineTo(20f)
                verticalLineTo(4f)
                close()
            }
        }
    }

    val SystemUpdate: ImageVector by lazy {
        icon("SystemUpdate") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(17f, 1.01f)
                lineTo(7f, 1f)
                curveTo(5.9f, 1f, 5f, 1.9f, 5f, 3f)
                verticalLineTo(21f)
                curveTo(5f, 22.1f, 5.9f, 23f, 7f, 23f)
                horizontalLineTo(17f)
                curveTo(18.1f, 23f, 19f, 22.1f, 19f, 21f)
                verticalLineTo(3f)
                curveTo(19f, 1.9f, 18.1f, 1.01f, 17f, 1.01f)
                close()
                moveTo(17f, 19f)
                horizontalLineTo(7f)
                verticalLineTo(5f)
                horizontalLineTo(17f)
                close()
                moveTo(16f, 13f)
                horizontalLineTo(13f)
                verticalLineTo(8f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(8f)
                lineTo(12f, 17f)
                close()
            }
        }
    }

    val Flame: ImageVector by lazy {
        icon("Flame") {
            path(fill = SolidColor(Color.White)) {
                moveTo(13.5f, 0.67f)
                reflectiveCurveTo(14.24f, 3.32f, 14.24f, 5.47f)
                curveTo(14.24f, 7.53f, 12.89f, 9.2f, 10.83f, 9.2f)
                curveTo(8.76f, 9.2f, 7.2f, 7.53f, 7.2f, 5.47f)
                lineTo(7.23f, 5.11f)
                curveTo(5.21f, 7.51f, 4f, 10.62f, 4f, 14f)
                curveTo(4f, 18.42f, 7.58f, 22f, 12f, 22f)
                curveTo(16.42f, 22f, 20f, 18.42f, 20f, 14f)
                curveTo(20f, 8.61f, 17.41f, 3.8f, 13.5f, 0.67f)
                close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(18f, 8f)
                horizontalLineTo(17f)
                verticalLineTo(6f)
                curveTo(17f, 3.24f, 14.76f, 1f, 12f, 1f)
                curveTo(9.24f, 1f, 7f, 3.24f, 7f, 6f)
                verticalLineTo(8f)
                horizontalLineTo(6f)
                curveTo(4.9f, 8f, 4f, 8.9f, 4f, 10f)
                verticalLineTo(20f)
                curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
                horizontalLineTo(18f)
                curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
                verticalLineTo(10f)
                curveTo(20f, 8.9f, 19.1f, 8f, 18f, 8f)
                close()
                moveTo(9f, 6f)
                curveTo(9f, 4.34f, 10.34f, 3f, 12f, 3f)
                curveTo(13.66f, 3f, 15f, 4.34f, 15f, 6f)
                verticalLineTo(8f)
                horizontalLineTo(9f)
                close()
                moveTo(12f, 17f)
                curveTo(10.9f, 17f, 10f, 16.1f, 10f, 15f)
                curveTo(10f, 13.9f, 10.9f, 13f, 12f, 13f)
                curveTo(13.1f, 13f, 14f, 13.9f, 14f, 15f)
                curveTo(14f, 16.1f, 13.1f, 17f, 12f, 17f)
                close()
            }
        }
    }

    val Grid: ImageVector by lazy {
        icon("Grid") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(20f, 2f)
                horizontalLineTo(4f)
                curveTo(2.9f, 2f, 2f, 2.9f, 2f, 4f)
                verticalLineTo(20f)
                curveTo(2f, 21.1f, 2.9f, 22f, 4f, 22f)
                horizontalLineTo(20f)
                curveTo(21.1f, 22f, 22f, 21.1f, 22f, 20f)
                verticalLineTo(4f)
                curveTo(22f, 2.9f, 21.1f, 2f, 20f, 2f)
                close()
                moveTo(8f, 20f); horizontalLineTo(4f); verticalLineTo(16f); horizontalLineTo(8f); close()
                moveTo(8f, 14f); horizontalLineTo(4f); verticalLineTo(10f); horizontalLineTo(8f); close()
                moveTo(8f, 8f); horizontalLineTo(4f); verticalLineTo(4f); horizontalLineTo(8f); close()
                moveTo(14f, 20f); horizontalLineTo(10f); verticalLineTo(16f); horizontalLineTo(14f); close()
                moveTo(14f, 14f); horizontalLineTo(10f); verticalLineTo(10f); horizontalLineTo(14f); close()
                moveTo(14f, 8f); horizontalLineTo(10f); verticalLineTo(4f); horizontalLineTo(14f); close()
                moveTo(20f, 20f); horizontalLineTo(16f); verticalLineTo(16f); horizontalLineTo(20f); close()
                moveTo(20f, 14f); horizontalLineTo(16f); verticalLineTo(10f); horizontalLineTo(20f); close()
                moveTo(20f, 8f); horizontalLineTo(16f); verticalLineTo(4f); horizontalLineTo(20f); close()
            }
        }
    }

    val MusicNote: ImageVector by lazy {
        icon("MusicNote") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 3f)
                verticalLineTo(13.55f)
                curveTo(11.41f, 13.21f, 10.73f, 13f, 10f, 13f)
                curveTo(7.79f, 13f, 6f, 14.79f, 6f, 17f)
                curveTo(6f, 19.21f, 7.79f, 21f, 10f, 21f)
                curveTo(12.21f, 21f, 14f, 19.21f, 14f, 17f)
                verticalLineTo(7f)
                horizontalLineTo(18f)
                verticalLineTo(3f)
                close()
            }
        }
    }

    val Hand: ImageVector by lazy {
        icon("Hand") {
            path(fill = SolidColor(Color.White)) {
                moveTo(21f, 10f)
                curveTo(21f, 9.17f, 20.33f, 8.5f, 19.5f, 8.5f)
                curveTo(18.67f, 8.5f, 18f, 9.17f, 18f, 10f)
                verticalLineTo(13f)
                horizontalLineTo(17f)
                verticalLineTo(5.5f)
                curveTo(17f, 4.67f, 16.33f, 4f, 15.5f, 4f)
                curveTo(14.67f, 4f, 14f, 4.67f, 14f, 5.5f)
                verticalLineTo(12f)
                horizontalLineTo(13f)
                verticalLineTo(3.5f)
                curveTo(13f, 2.67f, 12.33f, 2f, 11.5f, 2f)
                curveTo(10.67f, 2f, 10f, 2.67f, 10f, 3.5f)
                verticalLineTo(12f)
                horizontalLineTo(9f)
                verticalLineTo(5.5f)
                curveTo(9f, 4.67f, 8.33f, 4f, 7.5f, 4f)
                curveTo(6.67f, 4f, 6f, 4.67f, 6f, 5.5f)
                verticalLineTo(14.5f)
                lineTo(4.3f, 13.1f)
                curveTo(3.6f, 12.6f, 2.65f, 12.75f, 2.15f, 13.45f)
                curveTo(1.75f, 14.0f, 1.85f, 14.78f, 2.35f, 15.25f)
                lineTo(7.4f, 20.6f)
                curveTo(8.3f, 21.5f, 9.5f, 22f, 10.8f, 22f)
                horizontalLineTo(15.5f)
                curveTo(18.54f, 22f, 21f, 19.54f, 21f, 16.5f)
                close()
            }
        }
    }

    val MoreHoriz: ImageVector by lazy {
        icon("MoreHoriz") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 10f); curveTo(4.9f, 10f, 4f, 10.9f, 4f, 12f); curveTo(4f, 13.1f, 4.9f, 14f, 6f, 14f); curveTo(7.1f, 14f, 8f, 13.1f, 8f, 12f); curveTo(8f, 10.9f, 7.1f, 10f, 6f, 10f); close()
                moveTo(12f, 10f); curveTo(10.9f, 10f, 10f, 10.9f, 10f, 12f); curveTo(10f, 13.1f, 10.9f, 14f, 12f, 14f); curveTo(13.1f, 14f, 14f, 13.1f, 14f, 12f); curveTo(14f, 10.9f, 13.1f, 10f, 12f, 10f); close()
                moveTo(18f, 10f); curveTo(16.9f, 10f, 16f, 10.9f, 16f, 12f); curveTo(16f, 13.1f, 16.9f, 14f, 18f, 14f); curveTo(19.1f, 14f, 20f, 13.1f, 20f, 12f); curveTo(20f, 10.9f, 19.1f, 10f, 18f, 10f); close()
            }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(15.5f, 14f)
                horizontalLineTo(14.71f)
                lineTo(14.43f, 13.73f)
                curveTo(15.41f, 12.59f, 16f, 11.11f, 16f, 9.5f)
                curveTo(16f, 5.91f, 13.09f, 3f, 9.5f, 3f)
                curveTo(5.91f, 3f, 3f, 5.91f, 3f, 9.5f)
                curveTo(3f, 13.09f, 5.91f, 16f, 9.5f, 16f)
                curveTo(11.11f, 16f, 12.59f, 15.41f, 13.73f, 14.43f)
                lineTo(14f, 14.71f)
                verticalLineTo(15.5f)
                lineTo(19f, 20.49f)
                lineTo(20.49f, 19f)
                close()
                moveTo(9.5f, 14f)
                curveTo(7.01f, 14f, 5f, 11.99f, 5f, 9.5f)
                curveTo(5f, 7.01f, 7.01f, 5f, 9.5f, 5f)
                curveTo(11.99f, 5f, 14f, 7.01f, 14f, 9.5f)
                curveTo(14f, 11.99f, 11.99f, 14f, 9.5f, 14f)
                close()
            }
        }
    }

    val Upload: ImageVector by lazy {
        icon("Upload") {
            path(fill = SolidColor(Color.White)) {
                moveTo(9f, 16f)
                horizontalLineTo(15f)
                verticalLineTo(10f)
                horizontalLineTo(19f)
                lineTo(12f, 3f)
                lineTo(5f, 10f)
                horizontalLineTo(9f)
                close()
                moveTo(5f, 18f)
                horizontalLineTo(19f)
                verticalLineTo(20f)
                horizontalLineTo(5f)
                close()
            }
        }
    }

    val Favorite: ImageVector by lazy {
        icon("Favorite") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 21.35f)
                lineTo(10.55f, 20.03f)
                curveTo(5.4f, 15.36f, 2f, 12.28f, 2f, 8.5f)
                curveTo(2f, 5.42f, 4.42f, 3f, 7.5f, 3f)
                curveTo(9.24f, 3f, 10.91f, 3.81f, 12f, 5.09f)
                curveTo(13.09f, 3.81f, 14.76f, 3f, 16.5f, 3f)
                curveTo(19.58f, 3f, 22f, 5.42f, 22f, 8.5f)
                curveTo(22f, 12.28f, 18.6f, 15.36f, 13.45f, 20.04f)
                close()
            }
        }
    }

    val FavoriteBorder: ImageVector by lazy {
        icon("FavoriteBorder") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(16.5f, 3f)
                curveTo(14.76f, 3f, 13.09f, 3.81f, 12f, 5.09f)
                curveTo(10.91f, 3.81f, 9.24f, 3f, 7.5f, 3f)
                curveTo(4.42f, 3f, 2f, 5.42f, 2f, 8.5f)
                curveTo(2f, 12.28f, 5.4f, 15.36f, 10.55f, 20.04f)
                lineTo(12f, 21.35f)
                lineTo(13.45f, 20.03f)
                curveTo(18.6f, 15.36f, 22f, 12.28f, 22f, 8.5f)
                curveTo(22f, 5.42f, 19.58f, 3f, 16.5f, 3f)
                close()
                moveTo(12.1f, 18.55f)
                lineTo(12f, 18.65f)
                lineTo(11.9f, 18.55f)
                curveTo(7.14f, 14.24f, 4f, 11.39f, 4f, 8.5f)
                curveTo(4f, 6.5f, 5.5f, 5f, 7.5f, 5f)
                curveTo(9.04f, 5f, 10.54f, 5.99f, 11.07f, 7.36f)
                horizontalLineTo(12.94f)
                curveTo(13.46f, 5.99f, 14.96f, 5f, 16.5f, 5f)
                curveTo(18.5f, 5f, 20f, 6.5f, 20f, 8.5f)
                curveTo(20f, 11.39f, 16.86f, 14.24f, 12.1f, 18.55f)
                close()
            }
        }
    }

    val Play: ImageVector by lazy {
        icon("Play") {
            path(fill = SolidColor(Color.White)) {
                moveTo(8f, 5f)
                verticalLineTo(19f)
                lineTo(19f, 12f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 19f); horizontalLineTo(10f); verticalLineTo(5f); horizontalLineTo(6f); close()
                moveTo(14f, 5f); verticalLineTo(19f); horizontalLineTo(18f); verticalLineTo(5f); close()
            }
        }
    }

    val Replay: ImageVector by lazy {
        icon("Replay") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 5f)
                verticalLineTo(1f)
                lineTo(7f, 6f)
                lineTo(12f, 11f)
                verticalLineTo(7f)
                curveTo(15.31f, 7f, 18f, 9.69f, 18f, 13f)
                curveTo(18f, 16.31f, 15.31f, 19f, 12f, 19f)
                curveTo(8.69f, 19f, 6f, 16.31f, 6f, 13f)
                horizontalLineTo(4f)
                curveTo(4f, 17.42f, 7.58f, 21f, 12f, 21f)
                curveTo(16.42f, 21f, 20f, 17.42f, 20f, 13f)
                curveTo(20f, 8.58f, 16.42f, 5f, 12f, 5f)
                close()
            }
        }
    }

    val Delete: ImageVector by lazy {
        icon("Delete") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 19f)
                curveTo(6f, 20.1f, 6.9f, 21f, 8f, 21f)
                horizontalLineTo(16f)
                curveTo(17.1f, 21f, 18f, 20.1f, 18f, 19f)
                verticalLineTo(7f)
                horizontalLineTo(6f)
                close()
                moveTo(19f, 4f)
                horizontalLineTo(15.5f)
                lineTo(14.5f, 3f)
                horizontalLineTo(9.5f)
                lineTo(8.5f, 4f)
                horizontalLineTo(5f)
                verticalLineTo(6f)
                horizontalLineTo(19f)
                close()
            }
        }
    }

    val VolumeOff: ImageVector by lazy {
        icon("VolumeOff") {
            path(fill = SolidColor(Color.White)) {
                moveTo(16.5f, 12f)
                curveTo(16.5f, 10.23f, 15.48f, 8.71f, 14f, 7.97f)
                verticalLineTo(10.18f)
                lineTo(16.45f, 12.63f)
                curveTo(16.48f, 12.43f, 16.5f, 12.22f, 16.5f, 12f)
                close()
                moveTo(4.27f, 3f)
                lineTo(3f, 4.27f)
                lineTo(7.73f, 9f)
                horizontalLineTo(3f)
                verticalLineTo(15f)
                horizontalLineTo(7f)
                lineTo(12f, 20f)
                verticalLineTo(13.27f)
                lineTo(16.25f, 17.52f)
                curveTo(15.58f, 18.04f, 14.83f, 18.45f, 14f, 18.7f)
                verticalLineTo(20.77f)
                curveTo(15.38f, 20.45f, 16.63f, 19.81f, 17.69f, 18.95f)
                lineTo(19.73f, 21f)
                lineTo(21f, 19.73f)
                lineTo(4.27f, 3f)
                close()
                moveTo(12f, 4f)
                lineTo(9.91f, 6.09f)
                lineTo(12f, 8.18f)
                close()
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            path(fill = SolidColor(Color.White)) {
                moveTo(8.59f, 16.59f)
                lineTo(13.17f, 12f)
                lineTo(8.59f, 7.41f)
                lineTo(10f, 6f)
                lineTo(16f, 12f)
                lineTo(10f, 18f)
                close()
            }
        }
    }

    val SplitHands: ImageVector by lazy {
        icon("SplitHands") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                // Center vertical split divider (Left Bass | Right Melody)
                moveTo(11.25f, 4f)
                horizontalLineTo(12.75f)
                verticalLineTo(20f)
                horizontalLineTo(11.25f)
                close()
                // Left thumb zone rounded pad (x: 2..9.5, y: 6..18, r: 2)
                moveTo(4f, 6f)
                horizontalLineTo(7.5f)
                curveTo(8.6f, 6f, 9.5f, 6.9f, 9.5f, 8f)
                verticalLineTo(16f)
                curveTo(9.5f, 17.1f, 8.6f, 18f, 7.5f, 18f)
                horizontalLineTo(4f)
                curveTo(2.9f, 18f, 2f, 17.1f, 2f, 16f)
                verticalLineTo(8f)
                curveTo(2f, 6.9f, 2.9f, 6f, 4f, 6f)
                close()
                // Left thumb touchpoint circle cutout (cx: 5.75, cy: 12, r: 1.9)
                moveTo(5.75f, 10.1f)
                curveTo(6.8f, 10.1f, 7.65f, 10.95f, 7.65f, 12f)
                curveTo(7.65f, 13.05f, 6.8f, 13.9f, 5.75f, 13.9f)
                curveTo(4.7f, 13.9f, 3.85f, 13.05f, 3.85f, 12f)
                curveTo(3.85f, 10.95f, 4.7f, 10.1f, 5.75f, 10.1f)
                close()
                // Right thumb zone rounded pad (x: 14.5..22, y: 6..18, r: 2)
                moveTo(16.5f, 6f)
                horizontalLineTo(20f)
                curveTo(21.1f, 6f, 22f, 6.9f, 22f, 8f)
                verticalLineTo(16f)
                curveTo(22f, 17.1f, 21.1f, 18f, 20f, 18f)
                horizontalLineTo(16.5f)
                curveTo(15.4f, 18f, 14.5f, 17.1f, 14.5f, 16f)
                verticalLineTo(8f)
                curveTo(14.5f, 6.9f, 15.4f, 6f, 16.5f, 6f)
                close()
                // Right thumb touchpoint circle cutout (cx: 18.25, cy: 12, r: 1.9)
                moveTo(18.25f, 10.1f)
                curveTo(19.3f, 10.1f, 20.15f, 10.95f, 20.15f, 12f)
                curveTo(20.15f, 13.05f, 19.3f, 13.9f, 18.25f, 13.9f)
                curveTo(17.2f, 13.9f, 16.35f, 13.05f, 16.35f, 12f)
                curveTo(16.35f, 10.95f, 17.2f, 10.1f, 18.25f, 10.1f)
                close()
            }
        }
    }
}
