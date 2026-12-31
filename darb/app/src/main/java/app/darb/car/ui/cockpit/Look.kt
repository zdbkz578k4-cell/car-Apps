package app.darb.car.ui.cockpit

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import app.darb.car.library.signs.Finish
import net.prototux.aare.R
import net.prototux.aare.ui.theme.CarThemeSpec

/** A shadow under a card: its colour, how soft it is and how far below, in units. */
@Immutable
internal data class Cast(val color: Color, val soft: Float, val below: Float)

/** The picture behind everything, for lying and for upright screens; [soft]: the same seen through frosted glass. */
@Immutable
internal class Plate(@DrawableRes val wide: Int, @DrawableRes val tall: Int, @DrawableRes val wideSoft: Int, @DrawableRes val tallSoft: Int) {
    companion object {
        /** What the pictures show around the gauge's middle, in units: to its left, right, above and below (design/plates.sh). */
        val WIDE = floatArrayOf(640f, 1440f, 300f, 440f)
        val TALL = floatArrayOf(460f, 460f, 430f, 1090f)
    }
}

/** How the speed is shown. */
@Immutable
internal sealed interface GaugeLook {
    /** It's round to its rim, so it needs a place of its own as big as that (see [Dial]). */
    val whole: Boolean get() = this is Instrument

    /** What it's drawn with. */
    val pictures: List<Int> get() = when (this) { is Trail -> listOf(strip); is Instrument -> listOf(dial, lit) }

    /** The light a long exposure leaves on the road, bent round the dial as far as the speed ([strip]: that light, unrolled). */
    @Immutable
    class Trail(
        @DrawableRes val strip: Int,
        /** The light adds to what's behind it, as light does; by day it covers it, as paint does. */
        val shines: Boolean,
        val backing: List<Pair<Float, Color>>,
        val ring: Color, val rails: Color, val tick: Color,
        /** The light's colours from standing still to the speed now. */
        val along: List<Pair<Float, Color>>,
        val head: Color,
    ) : GaugeLook

    /** A turned metal instrument, and the same with its lamp on ([lit]), shown as far as the speed. */
    @Immutable
    class Instrument(@DrawableRes val dial: Int, @DrawableRes val lit: Int, val digits: Color, val high: Color) : GaugeLook
}

/** How the cockpit is dressed: everything of a look that isn't a place (those are [Plan]'s). */
@Immutable
internal class Look(
    /** Behind the plate, where a screen shows more than it. */
    val base: Color,
    val plate: Plate,
    val gauge: GaugeLook,
    /** Whose light the library's photographs are in. */
    val finish: Finish,
    /** The town behind the map's card while no map is on it. */
    @DrawableRes val town: Int,
    val ink: Color, val dim: Color, val accent: Color, val line: Color,
    val radius: Float, val railRadius: Float, val litRadius: Float, val coverRadius: Float, val tileRadius: Float,
    /** Cards are frosted glass: what's behind them shows, softly. */
    val glass: Boolean,
    val card: Brush, val edge: Brush, val edgeWidth: Float, val shadow: Cast,
    val chip: Brush, val tile: Brush, val tileInk: Color,
    val track: Color, val fill: List<Pair<Float, Color>>, val glow: Color, val knob: Brush,
    /** The lamp under the rail's place that's shown, what's written on it and its light round it. */
    val lit: Brush, val litInk: Color, val litGlow: Color,
    val play: Brush, val playInk: Color, val playGlow: Color,
    val turn: Brush, val turnInk: Color, val eta: Color, val etaInk: Color,
    val speedSize: Float, val speedWeight: FontWeight, val speedShadow: Color,
    /** Laid over the plate behind an app's lists, so that they read well on it. */
    val veil: Color,
    /** What lies on a live map is made of this. */
    val overMap: Brush,
) {
    /** This look in the other light: the day's by night, the night's by day. */
    val other: Look get() = when (this) { CityNight -> CityDay; CityDay -> CityNight; TitaniumNight -> TitaniumDay; else -> TitaniumNight }

    companion object {
        const val CITY = "darb_city"
        const val TITANIUM = "darb_titanium"

        fun of(theme: CarThemeSpec, night: Boolean): Look = when {
            theme.id == TITANIUM -> if (night) TitaniumNight else TitaniumDay
            night -> CityNight
            else -> CityDay
        }
    }
}

internal val LocalLook = staticCompositionLocalOf<Look> { error("no look") }

private fun white(alpha: Float) = Color.White.copy(alpha = alpha)

/** The two looks' lamps: the tail light of the town, dark enough at its foot for white letters, and the instrument's amber. */
private val Ember = slanted(180f, rgb(0xF4622F), rgb(0xC01F3E))
private val Amber = slanted(180f, rgb(0xFFB45C), rgb(0xEE7E18))

/** A town by the water after sunset, its road drawn by the cars' lights; cards of smoked glass. */
private val CityNight = Look(
    base = rgb(0x0D0A1C),
    plate = Plate(R.drawable.darb_city_night_wide, R.drawable.darb_city_night_tall, R.drawable.darb_city_night_wide_soft, R.drawable.darb_city_night_tall_soft),
    gauge = GaugeLook.Trail(
        R.drawable.darb_trail_night, shines = true,
        backing = listOf(0f to rgb(0x060612, .60f), .10f to rgb(0x060612, .60f), .66f to rgb(0x060612, .40f), 1f to rgb(0x060612, 0f)),
        ring = white(.17f), rails = white(.10f), tick = white(.30f),
        along = listOf(0f to rgb(0xD2E4FF), .28f to rgb(0xFFF0D6), .55f to rgb(0xFFC478), .8f to rgb(0xFF6034), 1f to rgb(0xFF281C)),
        head = rgb(0xFF281C),
    ),
    finish = Finish.CITY, town = R.drawable.darb_town_city_night,
    ink = Color.White, dim = rgb(0xE4E2FF, .72f), accent = rgb(0xFFB27A), line = white(.22f),
    radius = 28f, railRadius = 45f, litRadius = 30f, coverRadius = 20f, tileRadius = 15f,
    glass = true,
    card = slanted(155f, rgb(0x261E3E, .50f), rgb(0x0A0818, .66f)),
    edge = slantedAt(160f, 0f to white(.42f), .34f to white(.07f), .66f to white(.04f), 1f to rgb(0xFFAA82, .26f)), edgeWidth = 1f,
    shadow = Cast(rgb(0x02000E, .42f), 40f, 16f),
    chip = plain(white(.13f)), tile = plain(white(.12f)), tileInk = Color.White,
    track = white(.18f), fill = listOf(0f to rgb(0xFF4A2E), .6f to rgb(0xFFB27A), 1f to rgb(0xFFF3E0)), glow = rgb(0xFF6E46, .55f), knob = plain(Color.White),
    lit = Ember, litInk = Color.White, litGlow = rgb(0xFF6E46, .45f),
    play = slanted(180f, Color.White, rgb(0xFFE9D8)), playInk = rgb(0x1A1030), playGlow = rgb(0xFF8C5A, .38f),
    turn = slanted(120f, rgb(0xF2502E, .95f), rgb(0xD02640, .94f)), turnInk = Color.White, eta = rgb(0x120C26, .78f), etaInk = Color.White,
    speedSize = 122f, speedWeight = FontWeight.SemiBold, speedShadow = Color.Black.copy(alpha = .65f),
    veil = rgb(0x0D0A1C, .62f),
    overMap = slanted(155f, rgb(0x2B2248, .90f), rgb(0x100B22, .93f)),
)

/** The same town on a clear morning; cards of white glass, dark letters. */
private val CityDay = Look(
    base = rgb(0xE9EEF8),
    plate = Plate(R.drawable.darb_city_day_wide, R.drawable.darb_city_day_tall, R.drawable.darb_city_day_wide_soft, R.drawable.darb_city_day_tall_soft),
    gauge = GaugeLook.Trail(
        R.drawable.darb_trail_day, shines = false,
        backing = listOf(0f to white(.70f), .10f to white(.70f), .66f to white(.44f), 1f to white(0f)),
        ring = rgb(0x17132E, .24f), rails = rgb(0x17132E, .12f), tick = rgb(0x17132E, .42f),
        along = listOf(0f to rgb(0x3F7FDC), .30f to rgb(0x6E5FD0), .55f to rgb(0xD0447E), .8f to rgb(0xE8452C), 1f to rgb(0xD01A1A)),
        head = rgb(0xE8301E),
    ),
    finish = Finish.CITY, town = R.drawable.darb_town_city_day,
    ink = rgb(0x17132E), dim = rgb(0x241E44, .80f), accent = rgb(0xB92A16), line = rgb(0x17132E, .24f),
    radius = 28f, railRadius = 45f, litRadius = 30f, coverRadius = 20f, tileRadius = 15f,
    glass = true,
    card = slanted(155f, white(.70f), rgb(0xEEF3FF, .56f)),
    edge = slantedAt(160f, 0f to white(1f), .34f to white(.55f), .66f to white(.40f), 1f to rgb(0xFFE2D0, .85f)), edgeWidth = 1.2f,
    shadow = Cast(rgb(0x1E3264, .24f), 34f, 12f),
    chip = plain(white(.72f)), tile = plain(white(.72f)), tileInk = rgb(0xB92A16),
    track = rgb(0x17132E, .17f), fill = listOf(0f to rgb(0xFF8A4A), .6f to rgb(0xF0452C), 1f to rgb(0xC81E3C)), glow = rgb(0xF0452C, .30f), knob = plain(Color.White),
    lit = Ember, litInk = Color.White, litGlow = rgb(0xE63C32, .38f),
    play = slanted(180f, rgb(0xF9633E), rgb(0xD62A36)), playInk = Color.White, playGlow = rgb(0xE63C32, .34f),
    turn = slanted(120f, rgb(0xE04A2A, .97f), rgb(0xC01E36, .96f)), turnInk = Color.White, eta = white(.90f), etaInk = rgb(0x17132E),
    speedSize = 122f, speedWeight = FontWeight.SemiBold, speedShadow = white(.75f),
    veil = rgb(0xF4F7FD, .66f),
    overMap = slanted(155f, white(.95f), rgb(0xECF1FD, .92f)),
)

/** Brushed metal and a turned instrument lit in amber. */
private val TitaniumNight = Look(
    base = rgb(0x111317),
    plate = Plate(R.drawable.darb_titan_night_wide, R.drawable.darb_titan_night_tall, R.drawable.darb_titan_night_wide_soft, R.drawable.darb_titan_night_tall_soft),
    gauge = GaugeLook.Instrument(R.drawable.darb_dial_night, R.drawable.darb_dial_night_lit, digits = rgb(0xE9EBF0), high = rgb(0xFFA14A)),
    finish = Finish.TITANIUM, town = R.drawable.darb_town_titan_night,
    ink = rgb(0xF4F5F7), dim = rgb(0xD6DBE4, .72f), accent = rgb(0xFFA23C), line = white(.25f),
    radius = 20f, railRadius = 24f, litRadius = 18f, coverRadius = 14f, tileRadius = 13f,
    glass = false,
    card = slanted(180f, rgb(0x14161A, .97f), rgb(0x090A0C, .985f)),
    edge = slantedAt(180f, 0f to white(.75f), .22f to white(.12f), .70f to white(.05f), 1f to white(.28f)), edgeWidth = 1.2f,
    shadow = Cast(Color.Black.copy(alpha = .55f), 30f, 14f),
    chip = slanted(180f, rgb(0x2C2F35), rgb(0x17191D)), tile = slanted(180f, rgb(0x2B2E34), rgb(0x17191D)), tileInk = rgb(0xFFA23C),
    track = white(.13f), fill = listOf(0f to rgb(0xE0731A), 1f to rgb(0xFFB35A)), glow = rgb(0xFF8C28, .55f), knob = slanted(180f, Color.White, rgb(0xB9BEC8)),
    lit = Amber, litInk = rgb(0x1A0D02), litGlow = rgb(0xFF821E, .34f),
    play = slanted(180f, rgb(0xFFB861), rgb(0xEC7A16)), playInk = rgb(0x1A0D02), playGlow = rgb(0xFF821E, .30f),
    turn = slanted(180f, rgb(0x282B32, .97f), rgb(0x121418, .97f)), turnInk = rgb(0xFFB45C), eta = rgb(0x0E1013, .92f), etaInk = rgb(0xF4F5F7),
    speedSize = 104f, speedWeight = FontWeight.Medium, speedShadow = Color.Black.copy(alpha = .8f),
    veil = rgb(0x0A0B0D, .70f),
    overMap = slanted(180f, rgb(0x1A1C21, .97f), rgb(0x0A0B0D, .985f)),
)

/** The same metal in daylight, satin silver, its letters dark. */
private val TitaniumDay = Look(
    base = rgb(0xC9CED6),
    plate = Plate(R.drawable.darb_titan_day_wide, R.drawable.darb_titan_day_tall, R.drawable.darb_titan_day_wide_soft, R.drawable.darb_titan_day_tall_soft),
    gauge = GaugeLook.Instrument(R.drawable.darb_dial_day, R.drawable.darb_dial_day_lit, digits = rgb(0x1B1E24), high = rgb(0xB04600)),
    finish = Finish.TITANIUM, town = R.drawable.darb_town_titan_day,
    ink = rgb(0x14171C), dim = rgb(0x22282F, .80f), accent = rgb(0xAD4500), line = rgb(0x14171C, .26f),
    radius = 20f, railRadius = 24f, litRadius = 18f, coverRadius = 14f, tileRadius = 13f,
    glass = false,
    card = slanted(180f, rgb(0xFCFDFF, .97f), rgb(0xE2E5EB, .985f)),
    edge = slantedAt(180f, 0f to white(1f), .22f to rgb(0x78808C, .34f), .70f to rgb(0x78808C, .28f), 1f to rgb(0x5A626E, .55f)), edgeWidth = 1.2f,
    shadow = Cast(rgb(0x282E3A, .32f), 26f, 12f),
    chip = slanted(180f, Color.White, rgb(0xD6DAE1)), tile = slanted(180f, Color.White, rgb(0xDCE0E6)), tileInk = rgb(0xAD4500),
    track = rgb(0x14171C, .17f), fill = listOf(0f to rgb(0xF0901E), 1f to rgb(0xDE5E08)), glow = rgb(0xF0801E, .35f), knob = slanted(180f, Color.White, rgb(0xC6CBD4)),
    lit = Amber, litInk = rgb(0x1F0F00), litGlow = rgb(0xE67814, .36f),
    play = slanted(180f, rgb(0xFFB057), rgb(0xEE7410)), playInk = rgb(0x1F0F00), playGlow = rgb(0xE67814, .34f),
    turn = slanted(180f, rgb(0x282B32, .97f), rgb(0x121418, .97f)), turnInk = rgb(0xFFB45C), eta = white(.94f), etaInk = rgb(0x14171C),
    speedSize = 104f, speedWeight = FontWeight.Medium, speedShadow = white(.7f),
    veil = rgb(0xEEF0F4, .60f),
    overMap = slanted(180f, rgb(0xFCFDFF, .97f), rgb(0xE2E5EB, .985f)),
)
