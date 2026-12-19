package app.saathi.elder.ui.pages

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Consistent 24dp vector icon set (2dp rounded strokes) so structural UI never relies on emojis
 * or external icon-pack Gradle dependencies.
 */
object LinenIcons {
    private val Stroke = SolidColor(Color.Black)

    val ArrowBack: ImageVector by lazy {
        icon("ArrowBack") {
            path(stroke = Stroke, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(19f, 12f); lineTo(5f, 12f)
                moveTo(12f, 19f); lineTo(5f, 12f); lineTo(12f, 5f)
            }
        }
    }

    val Phone: ImageVector by lazy {
        icon("Phone") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(22f, 16.92f)
                verticalLineTo(19.92f)
                arcTo(2f, 2f, 0f, false, true, 19.82f, 21.92f)
                arcTo(19.79f, 19.79f, 0f, false, true, 11.19f, 18.85f)
                arcTo(19.5f, 19.5f, 0f, false, true, 5.19f, 12.85f)
                arcTo(19.79f, 19.79f, 0f, false, true, 2.12f, 4.18f)
                arcTo(2f, 2f, 0f, false, true, 4.11f, 2f)
                horizontalLineTo(7.11f)
                arcTo(2f, 2f, 0f, false, true, 9.11f, 3.72f)
                lineTo(9.81f, 6.53f)
                arcTo(2f, 2f, 0f, false, true, 9.36f, 8.64f)
                lineTo(8.09f, 9.91f)
                arcTo(16f, 16f, 0f, false, false, 14.09f, 15.91f)
                lineTo(15.36f, 14.64f)
                arcTo(2f, 2f, 0f, false, true, 17.47f, 14.19f)
                lineTo(20.28f, 14.89f)
                arcTo(2f, 2f, 0f, false, true, 22f, 16.92f)
                close()
            }
        }
    }

    val Shield: ImageVector by lazy {
        icon("Shield") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 22f)
                curveTo(12f, 22f, 20f, 18f, 20f, 12f)
                verticalLineTo(5f)
                lineTo(12f, 2f)
                lineTo(4f, 5f)
                verticalLineTo(12f)
                curveTo(4f, 18f, 12f, 22f, 12f, 22f)
                close()
            }
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(5f, 11f); horizontalLineTo(19f); verticalLineTo(21f); horizontalLineTo(5f); close()
                moveTo(7f, 11f); verticalLineTo(7f); arcTo(5f, 5f, 0f, false, true, 17f, 7f); verticalLineTo(11f)
            }
        }
    }

    val HeartPulse: ImageVector by lazy {
        icon("HeartPulse") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 21f)
                lineTo(4.5f, 13.5f)
                arcTo(5f, 5f, 0f, false, true, 11.6f, 6.4f)
                lineTo(12f, 6.8f)
                lineTo(12.4f, 6.4f)
                arcTo(5f, 5f, 0f, false, true, 19.5f, 13.5f)
                close()
                moveTo(7.5f, 12.5f); lineTo(10f, 12.5f); lineTo(11.3f, 9.8f); lineTo(13f, 14.8f); lineTo(14.3f, 12.5f); lineTo(16.5f, 12.5f)
            }
        }
    }

    val Alert: ImageVector by lazy {
        icon("Alert") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(10.29f, 3.86f); lineTo(1.82f, 18f)
                arcTo(2f, 2f, 0f, false, false, 3.53f, 21f)
                horizontalLineTo(20.47f)
                arcTo(2f, 2f, 0f, false, false, 22.18f, 18f)
                lineTo(13.71f, 3.86f)
                arcTo(2f, 2f, 0f, false, false, 10.29f, 3.86f)
                close()
                moveTo(12f, 9f); verticalLineTo(13f)
                moveTo(12f, 17f); lineTo(12.01f, 17f)
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        icon("CheckCircle") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(22f, 12f); arcTo(10f, 10f, 0f, true, true, 12f, 2f); arcTo(10f, 10f, 0f, false, true, 22f, 12f)
                moveTo(8.5f, 12.5f); lineTo(11f, 15f); lineTo(16f, 9.5f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        icon("Bell") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(18f, 8f); arcTo(6f, 6f, 0f, false, false, 6f, 8f); curveTo(6f, 15f, 3f, 17f, 3f, 17f); horizontalLineTo(21f); curveTo(21f, 17f, 18f, 15f, 18f, 8f)
                moveTo(10.3f, 21f); arcTo(2f, 2f, 0f, false, false, 13.7f, 21f)
            }
        }
    }

    val User: ImageVector by lazy {
        icon("User") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(20f, 21f); verticalLineTo(19f); arcTo(4f, 4f, 0f, false, false, 16f, 15f); horizontalLineTo(8f); arcTo(4f, 4f, 0f, false, false, 4f, 19f); verticalLineTo(21f)
                moveTo(16f, 7f); arcTo(4f, 4f, 0f, true, true, 8f, 7f); arcTo(4f, 4f, 0f, false, true, 16f, 7f)
            }
        }
    }

    val Eye: ImageVector by lazy {
        icon("Eye") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(1f, 12f); curveTo(3.5f, 7f, 7.5f, 5f, 12f, 5f); curveTo(16.5f, 5f, 20.5f, 7f, 23f, 12f)
                curveTo(20.5f, 17f, 16.5f, 19f, 12f, 19f); curveTo(7.5f, 19f, 3.5f, 17f, 1f, 12f); close()
                moveTo(15f, 12f); arcTo(3f, 3f, 0f, true, true, 9f, 12f); arcTo(3f, 3f, 0f, false, true, 15f, 12f)
            }
        }
    }

    val Speaker: ImageVector by lazy {
        icon("Speaker") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(11f, 5f); lineTo(6f, 9f); horizontalLineTo(2f); verticalLineTo(15f); horizontalLineTo(6f); lineTo(11f, 19f); close()
                moveTo(15.54f, 8.46f); arcTo(5f, 5f, 0f, false, true, 15.54f, 15.54f)
                moveTo(19.07f, 4.93f); arcTo(10f, 10f, 0f, false, true, 19.07f, 19.07f)
            }
        }
    }

    val Gear: ImageVector by lazy {
        icon("Gear") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(15f, 12f); arcTo(3f, 3f, 0f, true, true, 9f, 12f); arcTo(3f, 3f, 0f, false, true, 15f, 12f)
                moveTo(12f, 2f); verticalLineTo(4f); moveTo(12f, 20f); verticalLineTo(22f)
                moveTo(4.93f, 4.93f); lineTo(6.34f, 6.34f); moveTo(17.66f, 17.66f); lineTo(19.07f, 19.07f)
                moveTo(2f, 12f); horizontalLineTo(4f); moveTo(20f, 12f); horizontalLineTo(22f)
                moveTo(4.93f, 19.07f); lineTo(6.34f, 17.66f); moveTo(17.66f, 6.34f); lineTo(19.07f, 4.93f)
            }
        }
    }

    val Battery: ImageVector by lazy {
        icon("Battery") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(2f, 7f); horizontalLineTo(18f); verticalLineTo(17f); horizontalLineTo(2f); close()
                moveTo(22f, 10f); verticalLineTo(14f)
                moveTo(11f, 9f); lineTo(8f, 12f); horizontalLineTo(12f); lineTo(9f, 15f)
            }
        }
    }

    val Pill: ImageVector by lazy {
        icon("Pill") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(10.5f, 20.5f); lineTo(20.5f, 10.5f); arcTo(4.95f, 4.95f, 0f, true, false, 13.5f, 3.5f); lineTo(3.5f, 13.5f); arcTo(4.95f, 4.95f, 0f, true, false, 10.5f, 20.5f); close()
                moveTo(8.5f, 8.5f); lineTo(15.5f, 15.5f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 6f); horizontalLineTo(21f)
                moveTo(8f, 6f); verticalLineTo(4f); horizontalLineTo(16f); verticalLineTo(6f)
                moveTo(19f, 6f); verticalLineTo(20f); horizontalLineTo(5f); verticalLineTo(6f)
            }
        }
    }

    val Link: ImageVector by lazy {
        icon("Link") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(10f, 13f); arcTo(5f, 5f, 0f, false, false, 17.54f, 13.54f); lineTo(19.54f, 11.54f); arcTo(5f, 5f, 0f, false, false, 12.47f, 4.47f); lineTo(11f, 5.94f)
                moveTo(14f, 11f); arcTo(5f, 5f, 0f, false, false, 6.46f, 10.46f); lineTo(4.46f, 12.46f); arcTo(5f, 5f, 0f, false, false, 11.53f, 19.53f); lineTo(13f, 18.06f)
            }
        }
    }

    val HelpCircle: ImageVector by lazy {
        icon("HelpCircle") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(22f, 12f); arcTo(10f, 10f, 0f, true, true, 12f, 2f); arcTo(10f, 10f, 0f, false, true, 22f, 12f)
                moveTo(9.09f, 9f); arcTo(3f, 3f, 0f, false, true, 14.8f, 10f); curveTo(14.8f, 12f, 12f, 12.5f, 12f, 14f)
                moveTo(12f, 17.5f); lineTo(12.01f, 17.5f)
            }
        }
    }

    val Mic: ImageVector by lazy {
        icon("Mic") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(12f, 2f); arcTo(3f, 3f, 0f, false, false, 9f, 5f); verticalLineTo(11f); arcTo(3f, 3f, 0f, false, false, 15f, 11f); verticalLineTo(5f); arcTo(3f, 3f, 0f, false, false, 12f, 2f)
                moveTo(19f, 10f); verticalLineTo(11f); arcTo(7f, 7f, 0f, false, true, 5f, 11f); verticalLineTo(10f)
                moveTo(12f, 18f); verticalLineTo(22f)
                moveTo(8f, 22f); horizontalLineTo(16f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") {
            path(stroke = Stroke, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(9f, 18f); lineTo(15f, 12f); lineTo(9f, 6f)
            }
        }
    }

    val Menu: ImageVector by lazy {
        icon("Menu") {
            path(stroke = Stroke, strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 6f); horizontalLineTo(21f)
                moveTo(3f, 12f); horizontalLineTo(21f)
                moveTo(3f, 18f); horizontalLineTo(21f)
            }
        }
    }

    val Home: ImageVector by lazy {
        icon("Home") {
            path(stroke = Stroke, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(3f, 10.5f); lineTo(12f, 3f); lineTo(21f, 10.5f)
                verticalLineTo(20f); arcTo(1f, 1f, 0f, false, true, 20f, 21f)
                horizontalLineTo(4f); arcTo(1f, 1f, 0f, false, true, 3f, 20f); close()
                moveTo(9f, 21f); verticalLineTo(14f); horizontalLineTo(15f); verticalLineTo(21f)
            }
        }
    }

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()
}
