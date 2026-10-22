package com.ricardofrango.firebook.presentation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Icons from the design, drawn on a 24×24 grid. Tinted by the `Icon` that shows them. */
object FireBookIcons {
    /** Brand flame, filled. */
    val Flame: ImageVector = icon(
        "Flame",
        filled = "M12 2.5c.6 3.2 4.8 5.2 4.8 10.1A4.8 4.8 0 0 1 12 17.4a4.8 4.8 0 0 1-4.8-4.8c0-2.2 1.1-3.7 2.2-4.8.2 1.7 1 2.7 2 3-.4-3.2.6-6.2 1.6-7.9Z",
    )

    /** Circle with an exclamation mark, for errors. */
    val Error: ImageVector = icon("Error", stroke = "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0M12 8v5M12 16.5v.5")

    /** Crossed-out Wi-Fi, for no connection. */
    val Offline: ImageVector = icon(
        "Offline",
        stroke = "M1 1l22 22M8.5 16.5a5 5 0 0 1 7 0M2 8.8a15 15 0 0 1 4.2-2.6M22 8.8a15 15 0 0 0-8.2-3.7M5 12.9a10 10 0 0 1 3.1-2.1M16.9 12.9a10 10 0 0 0-4-2.3M12 20h.01",
    )

    val Home: ImageVector = icon("Home", stroke = "M3 10.5 12 3l9 7.5V21H3z")

    private fun icon(name: String, filled: String? = null, stroke: String? = null) =
        ImageVector.Builder(name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .apply {
                filled?.let { addPath(PathParser().parsePathString(it).toNodes(), fill = SolidColor(Color.Black)) }
                stroke?.let {
                    addPath(
                        PathParser().parsePathString(it).toNodes(),
                        stroke = SolidColor(Color.Black),
                        strokeLineWidth = 2f,
                        strokeLineCap = StrokeCap.Round,
                        strokeLineJoin = StrokeJoin.Round,
                    )
                }
            }
            .build()
}
