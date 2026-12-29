package app.darb.car.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The symbols on the signs: thick round lines, like a sign's pictograms, in a 24 x 24 box. */
internal object RoadIcons {
    /** Also on the library's own small signs (see SignPainter). */
    const val RADIO = "M4 9h16v11H4zM7 9l11-5M8.5 14.5a.01.01 0 1 0 .01 0M13 13h4M13 16.5h4"
    const val VOICE = "M4 10v4M8 6.5v11M12 3.5v17M16 7.5v9M20 10v4"
    const val GLOBE = "M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zM3 12h18M12 3c3 2.6 4 5.6 4 9s-1 6.4-4 9c-3-2.6-4-5.6-4-9s1-6.4 4-9z"

    val Quran = line("Quran", "M12 6.5C10 5 7 4.5 3 5v13c4-.5 7 0 9 1.5M12 6.5C14 5 17 4.5 21 5v13c-4-.5-7 0-9 1.5M12 6.5V19.5")
    val Podcast = line("Podcast", "M12 3a3.5 3.5 0 0 1 3.5 3.5v5a3.5 3.5 0 0 1-7 0v-5A3.5 3.5 0 0 1 12 3zM5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3M8.5 21h7")
    val Adab = line("Adab", "M20 4C12 4 7 8.5 6 16l-2 4M6 16c7 .5 12-3.5 14-12M9 13h6")
    val Radio = line("Radio", RADIO)
    val Maps = line("Maps", "M12 2.5L21.5 12L12 21.5L2.5 12zM9 15v-4h6M12.5 8.5L15 11l-2.5 2.5")
    val Call = line("Call", "M6 3h3.5l1.5 5-2.3 1.6a12 12 0 0 0 5.7 5.7L16 13l5 1.5V18a3 3 0 0 1-3 3A15 15 0 0 1 3 6a3 3 0 0 1 3-3z")
    val Apps = line("Apps", "M4 4h6.5v6.5H4zM13.5 4H20v6.5h-6.5zM4 13.5h6.5V20H4zM13.5 13.5H20V20h-6.5z")
    /** A voice, not another microphone: the podcasts have that one. */
    val Voice = line("Voice", VOICE, width = 2.6f)
    val Home = line("Home", "M3 11.5L12 4l9 7.5M5.5 10v10h13V10M10 20v-5.5h4V20")
    val Sun = line("Sun", "M12 8a4 4 0 1 0 0 8a4 4 0 0 0 0-8zM12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.4 1.4M17.6 17.6L19 19M19 5l-1.4 1.4M6.4 17.6L5 19", width = 2.4f)
    val Moon = line("Moon", "M20 14.5A8.5 8.5 0 1 1 9.5 4a7 7 0 0 0 10.5 10.5z", width = 2.4f)

    val Play = solid("Play", "M7 3.5v17L21 12z")
    val Pause = solid("Pause", "M6 4h4.5v16H6zM13.5 4H18v16h-4.5z")
    val Previous = solid("Previous", "M5 4h3v16H5zM20 4v16L9 12z")
    val Next = solid("Next", "M16 4h3v16h-3zM4 4l11 8-11 8z")
    val Stop = solid("Stop", "M5.5 5.5h13v13h-13z")

    private fun line(name: String, path: String, width: Float = 2.2f): ImageVector = builder(name).addPath(
        pathData = PathParser().parsePathString(path).toNodes(),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()

    private fun solid(name: String, path: String): ImageVector =
        builder(name).addPath(pathData = PathParser().parsePathString(path).toNodes(), fill = SolidColor(Color.Black)).build()

    private fun builder(name: String) = ImageVector.Builder("Darb.$name", 24.dp, 24.dp, 24f, 24f)
}
