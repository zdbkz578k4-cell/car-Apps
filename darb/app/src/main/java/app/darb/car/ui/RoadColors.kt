package app.darb.car.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Dark ink: lettering on light signs, and the lines around it. */
internal val SignInkDark = Color(0xFF14171A)

/** The paint of a lane line: the focus ring on dark signs too. */
internal val LaneAmber = Color(0xFFF2B705)

/** What the home screen's scene is painted with: a road under the sky, by day or by night. */
@Immutable
data class RoadColors(
    val sky: Color,
    /** The sun, or the moon. */
    val orb: Color,
    /** The town on the horizon. */
    val far: Color,
    /** What's beside the road. */
    val ground: Color,
    val road: Color,
    /** The road's edge lines, and what's written on the asphalt. */
    val line: Color,
    /** The signs' posts and beams. */
    val steel: Color,
) {
    companion object {
        val Night = RoadColors(
            sky = Color(0xFF121A24), orb = Color(0xFFE8ECEF), far = Color(0xFF22303E), ground = Color(0xFF242B31),
            road = Color(0xFF33393E), line = Color(0xFFDFE4E7), steel = Color(0xFF6B757D),
        )
        val Day = RoadColors(
            sky = Color(0xFF8FC3E0), orb = Color(0xFFFFF3C4), far = Color(0xFF7F9BAF), ground = Color(0xFFA7B3BB),
            road = Color(0xFF474C50), line = Color.White, steel = Color(0xFF6D777F),
        )

        fun of(night: Boolean) = if (night) Night else Day
    }
}

/** A sign's paint: its face, its lettering and inner line, and the ring the car's knob draws around it. */
@Immutable
data class SignPaint(val face: Color, val ink: Color, val focus: Color) {
    companion object {
        /** Motorway blue: podcasts, and the way home. */
        val Blue = SignPaint(Color(0xFF0A4F9E), Color.White, LaneAmber)
        /** The Quran's green, also a guide sign's. */
        val Green = SignPaint(Color(0xFF00613F), Color.White, LaneAmber)
        /** The brown of signs to places of culture: Arabic literature. */
        val Brown = SignPaint(Color(0xFF6A381C), Color.White, LaneAmber)
        /** Roadworks orange: the radio. */
        val Orange = SignPaint(Color(0xFFF08A00), SignInkDark, SignInkDark)
        /** Plain signs: the time, the maps, calls. */
        val White = SignPaint(Color(0xFFF7F7F3), SignInkDark, Color(0xFF0A4F9E))
        /** What another app plays. */
        val Grey = SignPaint(Color(0xFF39434B), Color.White, LaneAmber)
        /** The road's own colour: the speed, where it can't be painted on the asphalt. */
        val Asphalt = SignPaint(Color(0xFF33393E), Color.White, LaneAmber)
        /** Stops something that's on. */
        val Red = SignPaint(Color(0xFFB3261E), Color.White, LaneAmber)
    }
}
