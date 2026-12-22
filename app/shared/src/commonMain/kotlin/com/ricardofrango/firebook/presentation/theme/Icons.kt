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

    /** Two people, for "Utilizadores". */
    val Users: ImageVector = icon(
        "Users",
        stroke = "M9 11a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM2.5 20c.6-3.5 3.2-5.5 6.5-5.5s5.9 2 6.5 5.5M16 4.5a3.5 3.5 0 0 1 0 7M17.5 14.5c2 .7 3.2 2.5 3.5 5.5",
    )

    /** A building, for "Clientes". */
    val Building: ImageVector = icon("Building", stroke = "M4 21V4h10v17M14 9h6v12M2 21h20M7 8h1M10 8h1M7 12h1M10 12h1")

    val Phone: ImageVector = icon("Phone", stroke = "M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a1 1 0 0 1-1 1A16 16 0 0 1 4 5a1 1 0 0 1 1-1z")

    val Mail: ImageVector = icon("Mail", stroke = "M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zM3 7l9 6 9-6")

    val Edit: ImageVector = icon("Edit", stroke = "M4 20h4L19 9l-4-4L4 16v4zM13.5 6.5l4 4")

    val ChevronRight: ImageVector = icon("ChevronRight", stroke = "M9 6l6 6-6 6")

    /** Padlock, for blocked customers. */
    val Lock: ImageVector = icon("Lock", stroke = "M7 11h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2zM8 11V7a4 4 0 0 1 8 0v4")

    val Delete: ImageVector = icon("Delete", stroke = "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")

    val Search: ImageVector = icon("Search", stroke = "M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14zM20 20l-4.5-4.5")

    val Add: ImageVector = icon("Add", stroke = "M12 5v14M5 12h14")

    val ChevronDown: ImageVector = icon("ChevronDown", stroke = "M6 9l6 6 6-6")

    val Back: ImageVector = icon("Back", stroke = "M19 12H5M11 6l-6 6 6 6")

    val Close: ImageVector = icon("Close", stroke = "M6 6l12 12M18 6L6 18")

    val Copy: ImageVector = icon("Copy", stroke = "M9 9h11v11H9zM5 15V4h11")

    val Check: ImageVector = icon("Check", stroke = "M5 12.5l4.5 4.5L19 7.5")

    /** Circle with an "i", for hints. */
    val Info: ImageVector = icon("Info", stroke = "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zM12 11v5M12 7.5v.5")

    /** Key, for the temporary password. */
    val Key: ImageVector = icon(
        "Key",
        stroke = "M15 7a4 4 0 1 1-3.5 6L5 19v-3h2v-2h2l2.5-2.5A4 4 0 0 1 15 7z",
    )

    /** Two bars, for "Retirado temporariamente". */
    val Pause: ImageVector = icon("Pause", stroke = "M9 6v12M15 6v12")

    /** Two arrows in opposite directions, for "Substituído". */
    val Swap: ImageVector = icon("Swap", stroke = "M7 7h11l-3-3M17 17H6l3 3")

    /** Arrow to the right, for "Transferido" and links to another place. */
    val ArrowRight: ImageVector = icon("ArrowRight", stroke = "M4 12h14M14 6l6 6-6 6")

    /** Triangle with an exclamation mark, for something due soon. */
    val Warning: ImageVector = icon("Warning", stroke = "M12 4l9 16H3zM12 10v4M12 17v.5")

    /** Circle with a cross, for something overdue. */
    val Overdue: ImageVector = icon("Overdue", stroke = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M9 9l6 6M15 9l-6 6")

    val Calendar: ImageVector = icon("Calendar", stroke = "M5 5h14a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1zM4 10h16M8 3v4M16 3v4")

    /** An extinguisher, for empty lists. */
    val Extinguisher: ImageVector = icon("Extinguisher", stroke = "M9 4h6v3H9zM7 7h10v13H7z")

    /** Three dots, for "Mais ações". */
    val More: ImageVector = icon("More", stroke = "M5 12h.01M12 12h.01M19 12h.01")

    /** Clock, for alerts days before a maintenance. */
    val Clock: ImageVector = icon("Clock", stroke = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M12 7v5l3 2")

    /** Bell, for "Prazo hoje". */
    val Bell: ImageVector = icon("Bell", stroke = "M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9M13.7 21a2 2 0 0 1-3.4 0")

    /** Funnel, for filters. */
    val Filter: ImageVector = icon("Filter", stroke = "M3 5h18l-7 8v6l-4 2v-8z")

    /** Arrow into a tray, for "Exportar". */
    val Download: ImageVector = icon("Download", stroke = "M12 4v11M7 10l5 5 5-5M5 20h14")

    /** Page with a folded corner and two lines, for a PDF. */
    val Pdf: ImageVector = icon("Pdf", stroke = "M6 3h8l5 5v13H6zM14 3v5h5M9 14h6M9 17h6")

    /** Camera, for photos and "Tirar foto". */
    val Camera: ImageVector = icon("Camera", stroke = "M4 7h3l2-3h6l2 3h3v12H4zM8.5 13a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0")

    /** A picture, for "Escolher da galeria". */
    val Image: ImageVector = icon("Image", stroke = "M3 5h18v14H3zM3 16l5-5 4 4 3-3 6 6M15.5 9.5h.01")

    /** A crossed-out picture, for "Sem foto" and a photo that did not load. */
    val ImageOff: ImageVector = icon("ImageOff", stroke = "M3 3l18 18M21 16V5H8M3 7v12h14M3 16l5-5 3 3")

    /** Circular arrow, for "Tentar novamente". */
    val Retry: ImageVector = icon("Retry", stroke = "M20 11a8 8 0 1 0-2.3 5.7M20 4v7h-7")

    val ChevronLeft: ImageVector = icon("ChevronLeft", stroke = "M15 6l-6 6 6 6")

    val Logout: ImageVector = icon("Logout", stroke = "M15 4h4a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-4M10 17l5-5-5-5M15 12H4")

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
