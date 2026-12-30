package app.darb.car.ui.cockpit

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A part's place on the screen, in the plan's units, and how big its own units are in them: a card is
 * drawn once, for the screen it was designed on, and set smaller on a small one, its [letters] a
 * little less so.
 */
@Immutable
internal data class Spot(val at: Rect, val k: Float = 1f, val letters: Float = 1f) {
    /** Its own size, in its own units. */
    val width: Float get() = at.width / k
    val height: Float get() = at.height / k
}

/**
 * The gauge: its middle and the radius of its ring, in the plan's units. [whole]: an instrument, round
 * to its rim, which nothing may cover; otherwise an open arc, with nothing under its ends.
 */
@Immutable
internal data class Dial(val x: Float, val y: Float, val r: Float, val whole: Boolean = false) {
    /** How far it reaches from its middle: an instrument to its rim, an arc to its longest marks. */
    val reach: Float get() = r * (if (whole) RIM else MARKS) / RING

    /** The same below the middle: an arc's own ends, or the unit under the number. */
    val below: Float get() = if (whole) reach else r * 78 / RING

    /** Whether it's drawn anywhere on [at]. */
    fun touches(at: Rect): Boolean {
        val dx = x - x.coerceIn(at.left, at.right)
        val dy = y - y.coerceIn(at.top, at.bottom)
        return dx * dx + dy * dy < reach * reach && (whole || at.top < y + below)
    }

    /** Half of what it takes of the line [at]. */
    fun half(at: Float): Float = (at - y).let { d -> if (!whole && d >= below) 0f else sqrt((reach * reach - d * d).coerceAtLeast(0f)) }

    companion object {
        /** The ring's radius in the gauge's own drawing, an instrument's rim (design/titan.py) and the end of an arc's marks. */
        const val RING = 172f
        const val RIM = 214f
        const val MARKS = 202f
    }
}

/**
 * Where everything stands. The structure is StradaOS's (GPL-3.0): a strip of places at the driver's
 * side, the time above, the speed in the middle with what to go on with and the player under it, and
 * a column of cards. Reckoned in units of a drawing 1280 wide and 720 high; a small screen has a
 * drawing of its own, 800 by 480, and so has an upright one. What a screen has more than its drawing
 * goes to the middle, the map and the gauge; a very wide one gives the map a column to itself.
 */
@Immutable
internal class Plan private constructor(
    /** One unit on this screen. */
    val unit: Dp,
    val width: Float,
    val height: Float,
    val kind: Kind,
    val rail: Spot,
    /** The rail beside an app: longer by the way home. */
    val railBeside: Spot,
    /** The app beside it. */
    val app: Rect,
    val clock: Spot,
    val greeting: Spot,
    val gauge: Dial,
    /** The middles of the arrows at the gauge's sides. */
    val arrows: List<Offset>,
    /** What the cards under the gauge are, at the gauge's left and at its right: where reading starts. */
    val goOnLabels: List<Spot>,
    val goOn: List<Spot>,
    val player: Spot,
    val prayer: Spot,
    val kept: Spot,
    val map: Spot?,
    /** The driver sits on the right: everything is the other way round. */
    val mirrored: Boolean = false,
) {
    enum class Kind { FULL, SMALL, UPRIGHT }

    /** How big something [size] units wide is to be touched: a small drawing's cards are smaller, a finger isn't. */
    fun finger(size: Int): Int = if (kind == Kind.SMALL) size * 6 / 5 else size

    /** The rail lies along the bottom. */
    val railAcross: Boolean get() = kind == Kind.UPRIGHT

    /** Everything that takes a place of its own on the home screen; none may lie on another. */
    val parts: List<Pair<String, Rect>> get() = buildList {
        add("rail" to rail.at); add("clock" to clock.at); add("greeting" to greeting.at)
        goOnLabels.forEachIndexed { i, s -> add("label$i" to s.at) }
        goOn.forEachIndexed { i, s -> add("goOn$i" to s.at) }
        add("player" to player.at); add("prayer" to prayer.at)
        add("kept" to kept.at); map?.let { add("map" to it.at) }
    }

    /**
     * The small gauge and what plays, on a map that fills the screen: along its bottom between the
     * app's cards, [cards] units wide at the side reading starts, and its buttons, [buttons] units
     * wide at the other. On an upright screen they have a line of their own, between those and the rail.
     */
    fun hud(cards: Float, buttons: Float, fromLeft: Boolean): Spot {
        val small = kind == Kind.SMALL
        val k = if (small) .66f else if (railAcross) .86f else 1f
        val air = if (small) 10f else 16f
        val x0 = if (railAcross) app.left else app.left + (if (fromLeft) cards else buttons) + air
        val x1 = if (railAcross) app.right else app.right - (if (fromLeft) buttons else cards) - air
        val wide = min(x1 - x0, HUD_WIDE * k)
        val middle = (x0 + x1) / 2
        return Spot(Rect(middle - wide / 2, app.bottom - HUD_HIGH * k, middle + wide / 2, app.bottom), k, if (small) 1.2f else 1f)
    }

    /** The lowest an app's cards may reach on a map that fills the screen, with [hud] on it. */
    fun lowest(hud: Spot): Float = if (railAcross) hud.at.top - 12 else app.bottom

    /** The same plan for a driver on the right. */
    private fun mirrored(): Plan {
        fun Rect.flip() = Rect(this@Plan.width - right, top, this@Plan.width - left, bottom)
        fun Spot.flip() = copy(at = at.flip())
        return Plan(unit, width, height, kind, rail.flip(), railBeside.flip(), app.flip(), clock.flip(), greeting.flip(), gauge.copy(x = width - gauge.x),
            arrows.map { Offset(width - it.x, it.y) }, goOnLabels.map { it.flip() }, goOn.map { it.flip() }, player.flip(), prayer.flip(), kept.flip(), map?.flip(), mirrored = true)
    }

    companion object {
        /** The small gauge's height over a map, and the most it and what plays beside it take of its width. */
        const val HUD_HIGH = 150f
        private const val HUD_WIDE = 580f

        /** Under this many dp to a unit, the full drawing's lettering is too small to read while driving. */
        private const val SMALLEST = 0.8f

        /** The plan for a screen of [w] by [h]; [whole]: the look's gauge is an instrument (see [Dial]); [controls] is the control-size setting. */
        fun of(w: Dp, h: Dp, whole: Boolean, controls: Float = 1f, railOnRight: Boolean = false): Plan {
            val full = min(w.value / 1280f, h.value / 720f)
            val plan = when {
                h.value > w.value * 1.1f -> upright(w, h, whole)
                full / controls >= SMALLEST -> full(w, h, whole, full)
                else -> small(w, h, whole)
            }
            return if (railOnRight) plan.mirrored() else plan
        }

        /** The biggest gauge between [x0] and [x1] over the cards that begin at [low]: an instrument whole, with [air] round it; an arc over the line at [label]. */
        private fun gauge(x0: Float, x1: Float, top: Float, label: Float, low: Float, air: Float, whole: Boolean): Dial {
            val x = (x0 + x1) / 2
            if (whole) {
                val rim = min((low - air - top) / 2, (x1 - x0) / 2 - 60)
                return Dial(x, top + rim, rim * Dial.RING / Dial.RIM, whole = true)
            }
            val k = min(1.3f, min((label - top) / 306, (x1 - x0) / 640))
            return Dial(x, top + 206 * k, 172 * k)
        }

        /** The places for a word at both sides of [gauge], from [top] to [bottom], between [x0] and [x1]. */
        private fun corners(gauge: Dial, x0: Float, x1: Float, top: Float, bottom: Float, air: Float): List<Rect> {
            val half = gauge.half(top) + air
            return if (half <= air) halves(x0, x1, top, bottom, 0f) else listOf(Rect(x0, top, gauge.x - half, bottom), Rect(gauge.x + half, top, x1, bottom))
        }

        private fun full(w: Dp, h: Dp, whole: Boolean, unit: Float): Plan {
            val W = w.value / unit
            val H = h.value / unit
            val bottom = H - 16
            // The cards' column, and past this width one more, for the map alone.
            val two = W >= 1700
            val column = if (two) 396f else 396 + (W - 1280) * .35f
            val mapWidth = if (two) min(660f, 420 + (W - 1700) * .35f) else 0f
            val cards = if (two) W - 18 - mapWidth - 18 - column else W - 18 - column
            val x0 = 126f
            val x1 = cards - 18
            val player = bottom - 162
            val goOn = player - 12 - 78
            val gauge = gauge(x0, x1, if (whole) 77f else 84f, goOn - 28, goOn, 9f, whole)
            return Plan(
                unit = unit.dp, width = W, height = H, kind = Kind.FULL,
                rail = Spot(Rect(18f, 84f, 108f, bottom)), railBeside = Spot(Rect(18f, 16f, 108f, bottom)), app = Rect(x0, 16f, W - 18, bottom),
                clock = Spot(Rect(24f, 10f, cards - 18, 76f)), greeting = Spot(Rect(cards, 10f, W - 18, 76f)),
                gauge = gauge, arrows = listOf(Offset(x0 + 32, gauge.y), Offset(x1 - 32, gauge.y)),
                goOnLabels = corners(gauge, x0, x1, goOn - 28, goOn - 4, 10f).map { Spot(it) },
                goOn = halves(x0, x1, goOn, goOn + 78, 12f).map { Spot(it) },
                player = Spot(Rect(x0, player, x1, bottom)),
                prayer = Spot(Rect(cards, 84f, cards + column, 310f)),
                kept = Spot(Rect(cards, 324f, cards + column, if (two) bottom else 412f)),
                map = Spot(if (two) Rect(W - 18 - mapWidth, 84f, W - 18, bottom) else Rect(cards, 426f, W - 18, bottom)),
            )
        }

        private fun small(w: Dp, h: Dp, whole: Boolean): Plan {
            val unit = min(w.value / 800f, h.value / 480f)
            val W = w.value / unit
            val H = h.value / unit
            val bottom = H - 10
            val two = W >= 1060
            val column = if (two) 244f else 244 + (W - 800) * .35f
            val mapWidth = if (two) min(400f, 260 + (W - 1060) * .35f) else 0f
            val cards = if (two) W - 10 - mapWidth - 10 - column else W - 10 - column
            val x0 = 88f
            val x1 = cards - 10
            val player = bottom - 120
            val goOn = player - 8 - 52
            val gauge = gauge(x0, x1, if (whole) 48f else 52f, goOn - 20, goOn, 6f, whole)
            // The cards are two thirds of the full drawing's, their lettering a fifth bigger than that: it's read from the seat.
            fun spot(at: Rect, k: Float, letters: Float = 1.22f) = Spot(at, k, letters)
            return Plan(
                unit = unit.dp, width = W, height = H, kind = Kind.SMALL,
                rail = spot(Rect(10f, 52f, 78f, bottom), .755f, 1.12f), railBeside = spot(Rect(10f, 10f, 78f, bottom), .755f, 1.12f), app = Rect(x0, 10f, W - 10, bottom),
                clock = spot(Rect(14f, 5f, cards - 10, 47f), .66f), greeting = spot(Rect(cards, 5f, W - 10, 47f), .66f),
                gauge = gauge, arrows = listOf(Offset(x0 + 26, gauge.y), Offset(x1 - 26, gauge.y)),
                goOnLabels = corners(gauge, x0, x1, goOn - 21, goOn - 3, 6f).map { spot(it, .7f, 1.14f) },
                goOn = halves(x0, x1, goOn, goOn + 52, 8f).map { spot(it, .645f, 1.2f) },
                player = spot(Rect(x0, player, x1, bottom), .715f, 1.12f),
                prayer = spot(Rect(cards, 52f, cards + column, 196f), min(.64f, column / 396)),
                kept = spot(Rect(cards, 204f, cards + column, if (two) bottom else 264f), .66f),
                map = spot(if (two) Rect(W - 10 - mapWidth, 52f, W - 10, bottom) else Rect(cards, 272f, W - 10, bottom), .68f, 1.14f),
            )
        }

        private fun upright(w: Dp, h: Dp, whole: Boolean): Plan {
            val unit = min(w.value / 720f, h.value / 1090f)
            val W = w.value / unit
            val H = h.value / unit
            val x0 = 18f
            val x1 = W - 18
            val rail = Rect(x0, H - 18 - 96, x1, H - 18)
            val end = rail.top - 14
            // The cards have their heights; the gauge takes two thirds of the rest and the map what's left, if that's enough for one.
            val rest = end - 84 - (78 + 14 + 162 + 14 + 226 + 14)
            val goOn = 84 + (rest * .66f).coerceIn(300f, 460f)
            val gauge = gauge(x0, x1, 84f, goOn - 28, goOn, 10f, whole)
            val player = goOn + 78 + 14
            val cards = player + 162 + 14
            val map = cards + 226 + 14
            val maps = end - map >= 160
            val split = x0 + (x1 - x0 - 14) * .585f
            return Plan(
                unit = unit.dp, width = W, height = H, kind = Kind.UPRIGHT,
                rail = Spot(rail), railBeside = Spot(rail), app = Rect(x0, 18f, x1, end),
                clock = Spot(Rect(24f, 10f, x1 - 214, 76f)), greeting = Spot(Rect(x1 - 214, 10f, x1, 76f)),
                gauge = gauge, arrows = listOf(Offset(x0 + 32, gauge.y), Offset(x1 - 32, gauge.y)),
                goOnLabels = corners(gauge, x0, x1, goOn - 28, goOn - 4, 10f).map { Spot(it) },
                goOn = halves(x0, x1, goOn, goOn + 78, 12f).map { Spot(it) },
                player = Spot(Rect(x0, player, x1, player + 162)),
                prayer = Spot(Rect(x0, cards, split, if (maps) cards + 226 else end)),
                kept = Spot(Rect(split + 14, cards, x1, if (maps) cards + 226 else end)),
                map = if (maps) Spot(Rect(x0, map, x1, end)) else null,
            )
        }

        private fun halves(x0: Float, x1: Float, top: Float, bottom: Float, gap: Float): List<Rect> {
            val w = (x1 - x0 - gap) / 2
            return listOf(Rect(x0, top, x0 + w, bottom), Rect(x1 - w, top, x1, bottom))
        }
    }
}
