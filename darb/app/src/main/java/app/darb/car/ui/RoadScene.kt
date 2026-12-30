package app.darb.car.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp

/**
 * The home screen's background: the road ahead under the sky, and the gantry the signs hang from.
 * Nothing in it moves: it's what's behind the signs, not something to look at while driving.
 *
 * [horizon] is where the road starts, from the top; [unit] is how big one of the design's points
 * is on this screen. [gantry] draws the posts and beams, [margin] from the sides.
 */
@Composable
internal fun RoadScene(colors: RoadColors, horizon: Dp, unit: Dp, margin: Dp, gantry: Boolean, modifier: Modifier) {
    Spacer(modifier.drawWithCache {
        val u = unit.toPx()
        val w = size.width
        val h = size.height
        val hy = horizon.toPx()
        // The town stretches with the screen; the road keeps its shape.
        val x = w / DESIGN
        val town = Path().apply { for ((from, to, high) in TOWN) addRect(Rect(from * x, hy - high * u, to * x, hy)) }
        val cx = w / 2f
        val top = hy - 6 * u
        val length = h - top
        // Half the road's width [y] below its far end: in perspective, it grows evenly.
        fun half(y: Float) = 20 * u + y * ROAD_SPREAD
        fun trapezoid(topY: Float, topLeft: Float, topRight: Float, bottomY: Float, bottomLeft: Float, bottomRight: Float) = Path().apply {
            moveTo(topLeft, topY); lineTo(topRight, topY); lineTo(bottomRight, bottomY); lineTo(bottomLeft, bottomY); close()
        }
        val road = trapezoid(top, cx - half(0f), cx + half(0f), h, cx - half(length), cx + half(length))
        // An edge line, just inside the road: its width grows with the distance too.
        fun edge(side: Int): Path {
            val far = half(0f) - u
            val near = half(length) - length * 0.055f
            val farWidth = 2 * u
            val nearWidth = length * 0.12f
            return if (side < 0) trapezoid(top, cx - far, cx - far + farWidth, h, cx - near, cx - near + nearWidth)
            else trapezoid(top, cx + far - farWidth, cx + far, h, cx + near - nearWidth, cx + near)
        }
        val left = edge(-1)
        val right = edge(1)
        fun dash(from: Float, to: Float): Path {
            val a = u + from * DASH_SPREAD
            val b = u + to * DASH_SPREAD
            return trapezoid(top + from, cx - a, cx + a, top + to, cx - b, cx + b)
        }
        val dashes = listOf(dash(2 * u, 10 * u), dash(14 * u, 24 * u))
        val orbAt = Offset(206 * x, hy - 30 * u)
        val post = Size(10 * u, hy + 56 * u - 6 * u)
        val beam = Size(w - 2 * margin.toPx(), 5 * u)
        val side = margin.toPx()
        onDrawBehind {
            drawRect(colors.sky, size = Size(w, hy + 20 * u))
            drawCircle(colors.orb, radius = 24 * u, center = orbAt)
            drawPath(town, colors.far)
            drawRect(colors.ground, Offset(0f, hy - 4 * u), Size(w, h - hy + 4 * u))
            drawPath(road, colors.road)
            drawPath(left, colors.line)
            drawPath(right, colors.line)
            dashes.forEach { drawPath(it, LaneAmber) }
            if (gantry) {
                drawRect(colors.steel, topLeft = Offset(side, 6 * u), size = post)
                drawRect(colors.steel, topLeft = Offset(w - side - post.width, 6 * u), size = post)
                drawRect(colors.steel, topLeft = Offset(side, 6 * u), size = beam)
                drawRect(colors.steel, topLeft = Offset(side, 22 * u), size = beam)
            }
        }
    })
}

/** The width the scene was drawn at, and the town's houses on it: where each begins and ends, and how high it is. */
private const val DESIGN = 844f
private val TOWN = listOf(Triple(0, 34, 30), Triple(34, 62, 46), Triple(62, 96, 24), Triple(96, 122, 38), Triple(122, 156, 18), Triple(156, 252, 12), Triple(252, 284, 22), Triple(284, 312, 40),
    Triple(312, 348, 28), Triple(348, 372, 16), Triple(372, 472, 9), Triple(472, 500, 18), Triple(500, 536, 32), Triple(536, 558, 52), Triple(558, 598, 26), Triple(598, 630, 42), Triple(630, 676, 20),
    Triple(676, 700, 58), Triple(700, 742, 34), Triple(742, 780, 48), Triple(780, 844, 26))

/** How fast the road widens towards the driver, to each side. */
private const val ROAD_SPREAD = 1.45f

/** The same for a lane dash. */
private const val DASH_SPREAD = 0.13f
