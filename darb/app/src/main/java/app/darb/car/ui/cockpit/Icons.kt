package app.darb.car.ui.cockpit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The two looks' symbols: fine round lines in a 24 by 24 box, and the player's solid shapes. */
internal object Icons {
    val Quran = line("Quran", "M12 6.5C10 5 7 4.5 3 5v13c4-.5 7 0 9 1.5M12 6.5C14 5 17 4.5 21 5v13c-4-.5-7 0-9 1.5M12 6.5V19.5")
    val Podcast = line("Podcast", "M12 3a3.5 3.5 0 0 1 3.5 3.5v5a3.5 3.5 0 0 1-7 0v-5A3.5 3.5 0 0 1 12 3zM5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3M8.5 21h7")
    val Library = line("Library", "M4 15.5V12a8 8 0 0 1 16 0v3.5M5.500 13.500H7a1 1 0 0 1 1 1V19a1 1 0 0 1-1 1H6a2 2 0 0 1-2-2v-3a1.500 1.500 0 0 1 1.500-1.500zM18.500 13.500H17a1 1 0 0 0-1 1V19a1 1 0 0 0 1 1h1a2 2 0 0 0 2-2v-3a1.500 1.500 0 0 0-1.500-1.500z")
    val Adab = line("Adab", "M20 4C12 4 7 8.5 6 16l-2 4M6 16c7 .5 12-3.5 14-12M9 13h6")
    val Radio = line("Radio", "M4 9h16v11H4zM7 9l11-5M8.5 14.5a.01.01 0 1 0 .01 0M13 13h4M13 16.5h4")
    val Maps = line("Maps", "M12 21s7-6.2 7-11.5a7 7 0 1 0-14 0C5 14.8 12 21 12 21zM12 12a2.5 2.5 0 1 0 0-5a2.5 2.5 0 0 0 0 5z")
    val Call = line("Call", "M6 3h3.5l1.5 5-2.3 1.6a12 12 0 0 0 5.7 5.7L16 13l5 1.5V18a3 3 0 0 1-3 3A15 15 0 0 1 3 6a3 3 0 0 1 3-3z")
    val Apps = line("Apps", "M5 4h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM15 4h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z" +
        "M5 14h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1zM15 14h4a1 1 0 0 1 1 1v4a1 1 0 0 1-1 1h-4a1 1 0 0 1-1-1v-4a1 1 0 0 1 1-1z")
    val Voice = line("Voice", "M4 10v4M8 6.5v11M12 3.5v17M16 7.5v9M20 10v4", width = 2f)
    val Bell = line("Bell", "M6 16V11a6 6 0 1 1 12 0v5l1.5 2h-15zM10 21h4")
    val Home = line("Home", "M3.5 11.5L12 4l8.5 7.5M5.5 10v9a1 1 0 0 0 1 1h11a1 1 0 0 0 1-1v-9M10 20v-5.500h4V20")
    val Heart = line("Heart", "M12 20.3l-7.2-7.1a4.8 4.8 0 0 1 6.8-6.8l.4.4.4-.4a4.8 4.8 0 0 1 6.800 6.800z")
    val Moon = solid("Moon", "M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.500 10.500z")
    val Sun = ImageVector.Builder("Darb.Sun", 24.dp, 24.dp, 24f, 24f)
        .addPath(nodes("M12 7.3a4.7 4.7 0 1 0 0 9.4a4.7 4.7 0 0 0 0-9.4z"), fill = SolidColor(Color.Black))
        .addPath(nodes("M12 2v2.700M12 19.300v2.700M2 12h2.700M19.300 12h2.700M4.930 4.930l1.900 1.900M17.170 17.170l1.900 1.900M19.070 4.930l-1.900 1.900M6.830 17.170l-1.900 1.900"),
            stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round).build()
    val Open = line("Open", "M14 4h6v6M20 4l-6.500 6.500M10 20H4v-6M4 20l6.500-6.500", width = 2.1f)
    val Left = line("Left", "M15 5l-7 7 7 7", width = 2.2f)
    val Right = line("Right", "M9 5l7 7-7 7", width = 2.2f)
    val Turn = line("Turn", "M8 21v-8a4 4 0 0 1 4-4h8M15 4l5 5-5 5", width = 2.6f)

    val Play = solid("Play", "M8.2 4.6c0-1 1.1-1.6 2-1.1l10.6 6.900c.8.5.8 1.700 0 2.200L10.200 19.500c-.9.6-2 0-2-1.100z")
    val Pause = solid("Pause", "M7 4h3a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM14 4h3a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-3a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1z")
    val Previous = solid("Previous", "M5.500 5a1 1 0 0 1 2 0v14a1 1 0 0 1-2 0zM19 5.900v12.200c0 .9-1 1.400-1.700.9L9 12.900a1.100 1.100 0 0 1 0-1.800L17.300 5c.7-.5 1.700 0 1.700.9z")
    val Next = solid("Next", "M18.500 5a1 1 0 0 0-2 0v14a1 1 0 0 0 2 0zM5 5.900v12.200c0 .9 1 1.400 1.700.9L15 12.900a1.100 1.100 0 0 0 0-1.800L6.700 5C6 4.500 5 5 5 5.900z")
    val Stop = solid("Stop", "M7 6h10a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1z")

    private fun nodes(path: String) = PathParser().parsePathString(path).toNodes()

    private fun line(name: String, path: String, width: Float = 1.85f): ImageVector = ImageVector.Builder("Darb.$name", 24.dp, 24.dp, 24f, 24f)
        .addPath(nodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = width, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()

    private fun solid(name: String, path: String): ImageVector = ImageVector.Builder("Darb.$name", 24.dp, 24.dp, 24f, 24f)
        .addPath(nodes(path), fill = SolidColor(Color.Black)).build()
}
