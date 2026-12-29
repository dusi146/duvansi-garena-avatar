package io.github.yakayna.garenaavatar.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Minimal, consistent 1.9dp stroke icons crafted for the Liquid Glass UI.
 * Keeps the APK lean and guarantees uniform visual weight across screens.
 */
object AppIcons {
    val Menu: ImageVector by lazy {
        strokeIcon("Menu") {
            moveTo(4.5f, 8.5f); lineTo(19.5f, 8.5f)
            moveTo(4.5f, 15.5f); lineTo(14.5f, 15.5f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            moveTo(6.5f, 6.5f); lineTo(17.5f, 17.5f)
            moveTo(17.5f, 6.5f); lineTo(6.5f, 17.5f)
        }
    }

    val User: ImageVector by lazy {
        strokeIcon("User") {
            moveTo(12f, 11.2f)
            curveTo(14.21f, 11.2f, 16f, 9.41f, 16f, 7.2f)
            curveTo(16f, 4.99f, 14.21f, 3.2f, 12f, 3.2f)
            curveTo(9.79f, 3.2f, 8f, 4.99f, 8f, 7.2f)
            curveTo(8f, 9.41f, 9.79f, 11.2f, 12f, 11.2f)
            close()
            moveTo(4.5f, 20.5f)
            curveTo(4.5f, 16.9f, 7.86f, 14.2f, 12f, 14.2f)
            curveTo(16.14f, 14.2f, 19.5f, 16.9f, 19.5f, 20.5f)
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("Lock") {
            moveTo(6.5f, 10.5f)
            lineTo(17.5f, 10.5f)
            curveTo(18.6f, 10.5f, 19.5f, 11.4f, 19.5f, 12.5f)
            lineTo(19.5f, 18.5f)
            curveTo(19.5f, 19.6f, 18.6f, 20.5f, 17.5f, 20.5f)
            lineTo(6.5f, 20.5f)
            curveTo(5.4f, 20.5f, 4.5f, 19.6f, 4.5f, 18.5f)
            lineTo(4.5f, 12.5f)
            curveTo(4.5f, 11.4f, 5.4f, 10.5f, 6.5f, 10.5f)
            close()
            moveTo(8f, 10.5f)
            lineTo(8f, 7.5f)
            curveTo(8f, 5.29f, 9.79f, 3.5f, 12f, 3.5f)
            curveTo(14.21f, 3.5f, 16f, 5.29f, 16f, 7.5f)
            lineTo(16f, 10.5f)
        }
    }

    val Eye: ImageVector by lazy {
        strokeIcon("Eye") {
            moveTo(2.5f, 12f)
            curveTo(4.7f, 7.8f, 8.1f, 5.8f, 12f, 5.8f)
            curveTo(15.9f, 5.8f, 19.3f, 7.8f, 21.5f, 12f)
            curveTo(19.3f, 16.2f, 15.9f, 18.2f, 12f, 18.2f)
            curveTo(8.1f, 18.2f, 4.7f, 16.2f, 2.5f, 12f)
            close()
            moveTo(12f, 14.8f)
            curveTo(13.55f, 14.8f, 14.8f, 13.55f, 14.8f, 12f)
            curveTo(14.8f, 10.45f, 13.55f, 9.2f, 12f, 9.2f)
            curveTo(10.45f, 9.2f, 9.2f, 10.45f, 9.2f, 12f)
            curveTo(9.2f, 13.55f, 10.45f, 14.8f, 12f, 14.8f)
            close()
        }
    }

    val EyeOff: ImageVector by lazy {
        strokeIcon("EyeOff") {
            moveTo(3.5f, 3.5f); lineTo(20.5f, 20.5f)
            moveTo(9.9f, 6.1f)
            curveTo(10.6f, 5.9f, 11.3f, 5.8f, 12f, 5.8f)
            curveTo(15.9f, 5.8f, 19.3f, 7.8f, 21.5f, 12f)
            curveTo(20.6f, 13.7f, 19.4f, 15.1f, 18.0f, 16.1f)
            moveTo(14.1f, 17.9f)
            curveTo(13.4f, 18.1f, 12.7f, 18.2f, 12f, 18.2f)
            curveTo(8.1f, 18.2f, 4.7f, 16.2f, 2.5f, 12f)
            curveTo(3.5f, 10.1f, 4.8f, 8.6f, 6.4f, 7.6f)
        }
    }

    val Photo: ImageVector by lazy {
        strokeIcon("Photo") {
            moveTo(5.5f, 4.5f)
            lineTo(18.5f, 4.5f)
            curveTo(19.6f, 4.5f, 20.5f, 5.4f, 20.5f, 6.5f)
            lineTo(20.5f, 17.5f)
            curveTo(20.5f, 18.6f, 19.6f, 19.5f, 18.5f, 19.5f)
            lineTo(5.5f, 19.5f)
            curveTo(4.4f, 19.5f, 3.5f, 18.6f, 3.5f, 17.5f)
            lineTo(3.5f, 6.5f)
            curveTo(3.5f, 5.4f, 4.4f, 4.5f, 5.5f, 4.5f)
            close()
            moveTo(3.8f, 16.2f); lineTo(8.8f, 11.4f); lineTo(13.2f, 15.5f)
            lineTo(16.0f, 12.8f); lineTo(20.2f, 16.8f)
            moveTo(9.2f, 9.5f)
            curveTo(9.86f, 9.5f, 10.4f, 8.96f, 10.4f, 8.3f)
            curveTo(10.4f, 7.64f, 9.86f, 7.1f, 9.2f, 7.1f)
            curveTo(8.54f, 7.1f, 8.0f, 7.64f, 8.0f, 8.3f)
            curveTo(8.0f, 8.96f, 8.54f, 9.5f, 9.2f, 9.5f)
            close()
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            moveTo(9f, 9f)
            lineTo(17.5f, 9f)
            curveTo(18.6f, 9f, 19.5f, 9.9f, 19.5f, 11f)
            lineTo(19.5f, 18.5f)
            curveTo(19.5f, 19.6f, 18.6f, 20.5f, 17.5f, 20.5f)
            lineTo(10.5f, 20.5f)
            curveTo(9.4f, 20.5f, 8.5f, 19.6f, 8.5f, 18.5f)
            lineTo(8.5f, 10.5f)
            curveTo(8.5f, 9.67f, 8.7f, 9f, 9f, 9f)
            close()
            moveTo(6.2f, 15.2f)
            lineTo(5.8f, 15.2f)
            curveTo(4.8f, 15.2f, 4f, 14.4f, 4f, 13.4f)
            lineTo(4f, 5.8f)
            curveTo(4f, 4.8f, 4.8f, 4f, 5.8f, 4f)
            lineTo(13.4f, 4f)
            curveTo(14.4f, 4f, 15.2f, 4.8f, 15.2f, 5.8f)
            lineTo(15.2f, 6.4f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check", strokeWidth = 2.2f) {
            moveTo(5f, 12.5f); lineTo(9.8f, 17.2f); lineTo(19.2f, 7.2f)
        }
    }

    val ExternalLink: ImageVector by lazy {
        strokeIcon("ExternalLink") {
            moveTo(14f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 10f)
            moveTo(19.2f, 4.8f); lineTo(11f, 13f)
            moveTo(10.5f, 6.5f); lineTo(6.5f, 6.5f)
            curveTo(5.4f, 6.5f, 4.5f, 7.4f, 4.5f, 8.5f)
            lineTo(4.5f, 17.5f)
            curveTo(4.5f, 18.6f, 5.4f, 19.5f, 6.5f, 19.5f)
            lineTo(15.5f, 19.5f)
            curveTo(16.6f, 19.5f, 17.5f, 18.6f, 17.5f, 17.5f)
            lineTo(17.5f, 13.5f)
        }
    }

    val Sun: ImageVector by lazy {
        strokeIcon("Sun") {
            moveTo(12f, 16f)
            curveTo(14.21f, 16f, 16f, 14.21f, 16f, 12f)
            curveTo(16f, 9.79f, 14.21f, 8f, 12f, 8f)
            curveTo(9.79f, 8f, 8f, 9.79f, 8f, 12f)
            curveTo(8f, 14.21f, 9.79f, 16f, 12f, 16f)
            close()
            moveTo(12f, 3f); lineTo(12f, 5f)
            moveTo(12f, 19f); lineTo(12f, 21f)
            moveTo(3f, 12f); lineTo(5f, 12f)
            moveTo(19f, 12f); lineTo(21f, 12f)
            moveTo(5.6f, 5.6f); lineTo(7f, 7f)
            moveTo(17f, 17f); lineTo(18.4f, 18.4f)
            moveTo(18.4f, 5.6f); lineTo(17f, 7f)
            moveTo(7f, 17f); lineTo(5.6f, 18.4f)
        }
    }

    val Moon: ImageVector by lazy {
        strokeIcon("Moon") {
            moveTo(19.6f, 14.4f)
            curveTo(18.5f, 15.0f, 17.2f, 15.3f, 15.8f, 15.3f)
            curveTo(11.3f, 15.3f, 7.7f, 11.7f, 7.7f, 7.2f)
            curveTo(7.7f, 5.8f, 8.0f, 4.5f, 8.6f, 3.4f)
            curveTo(5.4f, 4.7f, 3.2f, 7.9f, 3.2f, 11.6f)
            curveTo(3.2f, 16.5f, 7.2f, 20.5f, 12.1f, 20.5f)
            curveTo(15.8f, 20.5f, 19.0f, 18.3f, 19.6f, 14.4f)
            close()
        }
    }

    val Logout: ImageVector by lazy {
        strokeIcon("Logout") {
            moveTo(10f, 4.5f); lineTo(6.5f, 4.5f)
            curveTo(5.4f, 4.5f, 4.5f, 5.4f, 4.5f, 6.5f)
            lineTo(4.5f, 17.5f)
            curveTo(4.5f, 18.6f, 5.4f, 19.5f, 6.5f, 19.5f)
            lineTo(10f, 19.5f)
            moveTo(15.5f, 8.5f); lineTo(19.5f, 12f); lineTo(15.5f, 15.5f)
            moveTo(9.5f, 12f); lineTo(19.2f, 12f)
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("Trash") {
            moveTo(4.5f, 7f); lineTo(19.5f, 7f)
            moveTo(9.5f, 7f); lineTo(9.5f, 4.8f); lineTo(14.5f, 4.8f); lineTo(14.5f, 7f)
            moveTo(6.8f, 7f); lineTo(7.6f, 18.5f)
            curveTo(7.7f, 19.6f, 8.5f, 20.5f, 9.6f, 20.5f)
            lineTo(14.4f, 20.5f)
            curveTo(15.5f, 20.5f, 16.3f, 19.6f, 16.4f, 18.5f)
            lineTo(17.2f, 7f)
        }
    }

    val Heart: ImageVector by lazy {
        strokeIcon("Heart") {
            moveTo(12f, 19.6f)
            curveTo(12f, 19.6f, 4f, 14.8f, 4f, 9.1f)
            curveTo(4f, 6.4f, 6.1f, 4.4f, 8.7f, 4.4f)
            curveTo(10.2f, 4.4f, 11.4f, 5.1f, 12f, 6.2f)
            curveTo(12.6f, 5.1f, 13.8f, 4.4f, 15.3f, 4.4f)
            curveTo(17.9f, 4.4f, 20f, 6.4f, 20f, 9.1f)
            curveTo(20f, 14.8f, 12f, 19.6f, 12f, 19.6f)
            close()
        }
    }

    val RotateCw: ImageVector by lazy {
        strokeIcon("RotateCw") {
            moveTo(20f, 5.5f); lineTo(20f, 10f); lineTo(15.5f, 10f)
            moveTo(19.6f, 9.9f)
            curveTo(18.6f, 6.6f, 15.6f, 4.2f, 12f, 4.2f)
            curveTo(7.7f, 4.2f, 4.2f, 7.7f, 4.2f, 12f)
            curveTo(4.2f, 16.3f, 7.7f, 19.8f, 12f, 19.8f)
            curveTo(15.4f, 19.8f, 18.3f, 17.6f, 19.3f, 14.5f)
        }
    }

    val Crop: ImageVector by lazy {
        strokeIcon("Crop") {
            moveTo(6.5f, 3.5f); lineTo(6.5f, 15.5f)
            curveTo(6.5f, 16.6f, 7.4f, 17.5f, 8.5f, 17.5f)
            lineTo(20.5f, 17.5f)
            moveTo(3.5f, 6.5f); lineTo(15.5f, 6.5f)
            curveTo(16.6f, 6.5f, 17.5f, 7.4f, 17.5f, 8.5f)
            lineTo(17.5f, 20.5f)
        }
    }

    private fun strokeIcon(
        name: String,
        strokeWidth: Float = 1.9f,
        builder: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(
        fill = null,
        stroke = SolidColor(Color.White),
        strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = builder,
    ).build()
}
