package app.darb.car.ui.cockpit

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import net.prototux.aare.host.templates.panelWidth
import net.prototux.aare.ui.theme.CarDimens
import net.prototux.aare.ui.theme.scaled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where everything stands on the screens cars have: each part has a place of its own, and nothing lies on the gauge. */
class PlanTest {
    private val screens = listOf(
        800 to 480, 914 to 549, 1024 to 600, 960 to 540, 1024 to 768, 1280 to 480, 1280 to 720, 1280 to 768, 1280 to 800, 1360 to 768, 1440 to 540,
        1600 to 720, 1600 to 900, 1707 to 640, 1920 to 720, 1920 to 1080, 2560 to 960, 1440 to 480, 1536 to 598, 1920 to 640, 2331 to 774, 720 to 1280, 600 to 1024, 768 to 1024, 768 to 1152, 1080 to 1920,
    )

    private fun every(check: (name: String, plan: Plan) -> Unit) {
        for ((w, h) in screens) for (whole in listOf(true, false)) for (right in listOf(false, true)) for (controls in listOf(1f, 1.3f)) {
            check("$w x $h${if (whole) ", an instrument" else ""}${if (right) ", driver on the right" else ""}${if (controls > 1) ", big controls" else ""}",
                Plan.of(w.dp, h.dp, whole, controls, right))
        }
    }

    @Test fun `no part lies on another or leaves the screen`() = every { name, plan ->
        val screen = Rect(0f, 0f, plan.width, plan.height)
        val parts = plan.parts
        for ((i, a) in parts.withIndex()) {
            assertTrue("$name: ${a.first} ${a.second} in $screen", a.second.left >= 0 && a.second.top >= 0 && a.second.right <= screen.right + .1f && a.second.bottom <= screen.bottom + .1f)
            assertTrue("$name: ${a.first} has a size", a.second.width > 0 && a.second.height > 0)
            for (b in parts.drop(i + 1)) assertFalse("$name: ${a.first} ${a.second} on ${b.first} ${b.second}", a.second.deflate(.1f).overlaps(b.second.deflate(.1f)))
        }
    }

    @Test fun `nothing lies on the gauge`() = every { name, plan ->
        for ((part, at) in plan.parts) assertFalse("$name: $part $at on ${plan.gauge}", plan.gauge.touches(at))
        val g = plan.gauge
        assertTrue("$name: ${g} below the top", g.y - g.reach >= 40)
        // The arrows at its sides are a finger wide.
        for (at in plan.arrows) assertFalse("$name: an arrow at $at on $g", g.touches(Rect(at, 22f)))
    }

    @Test fun `beside an app the time stands over the rail, and neither is in the app's way`() = every { name, plan ->
        val time = plan.time?.at
        assertEquals("$name: only a rail along the bottom has the time itself", plan.railAcross, time == null)
        for (at in listOfNotNull(plan.rail.at, time)) assertFalse("$name: $at on the app at ${plan.app}", at.overlaps(plan.app))
        if (time != null) assertTrue("$name: $time over ${plan.rail.at}", time.bottom < plan.rail.at.top && time.left == plan.rail.at.left && time.right == plan.rail.at.right && time.top >= 0)
    }

    @Test fun `the gauge can be read from the seat`() = every { name, plan ->
        // Its digits are two thirds of the ring's radius high: about a centimetre on the smallest screens.
        assertTrue("$name: ${plan.gauge.r * plan.unit.value} dp", plan.gauge.r * plan.unit.value >= 84)
    }

    @Test fun `on a map that fills the screen the small gauge has a place between the app's cards and its buttons`() {
        for ((w, h) in screens) for (right in listOf(false, true)) for (controls in listOf(1f, 1.3f)) for (fromLeft in listOf(false, true)) {
            val plan = Plan.of(w.dp, h.dp, false, controls, right)
            val name = "$w x $h${if (right) ", driver on the right" else ""}${if (controls > 1) ", big controls" else ""}${if (fromLeft) ", from left to right" else ""}"
            val cards = panelWidth(plan.unit * plan.app.width) / plan.unit
            val buttons = CarDimens().scaled(controls).touchTarget / plan.unit
            val hud = plan.hud(cards, buttons, fromLeft)
            val app = plan.app
            assertTrue("$name: ${hud.at} in $app", hud.at.left >= app.left - .1f && hud.at.right <= app.right + .1f && hud.at.top > app.center.y && hud.at.bottom <= app.bottom + .1f)
            assertFalse("$name: ${hud.at} on the rail", hud.at.overlaps(plan.rail.at))
            // An app's cards take their whole side of the map, its buttons the other; on an upright screen both end above.
            val low = plan.lowest(hud)
            val left = if (fromLeft) cards else buttons
            val sides = if (plan.railAcross) listOf(Rect(app.left, app.top, app.right, low)) else listOf(Rect(app.left, app.top, app.left + left, low), Rect(app.right - (cards + buttons - left), app.top, app.right, low))
            for (side in sides) assertFalse("$name: ${hud.at} on $side", hud.at.inflate(6f).overlaps(side))
            // The gauge, a cover, a word or two and the button to stop it.
            assertTrue("$name: ${hud.width} units for what plays", hud.width >= Plan.HUD_HIGH + 190)
        }
    }

    @Test fun `an instrument is known by its rim, an arc by its open bottom`() {
        val whole = Dial(500f, 300f, 172f, whole = true)
        assertTrue(whole.touches(Rect(480f, 505f, 520f, 600f)))
        assertFalse(whole.touches(Rect(480f, 515f, 520f, 600f)))
        assertFalse("beside its round bottom", whole.touches(Rect(690f, 440f, 760f, 470f)))
        val arc = Dial(500f, 300f, 172f)
        assertFalse(arc.touches(Rect(300f, 380f, 700f, 500f)))
        assertTrue(arc.touches(Rect(300f, 370f, 700f, 500f)))
        assertEquals(Offset(500f, 300f), Offset(arc.x, arc.y))
    }

    @Test fun `for a driver on the right it's all the other way round`() {
        for ((w, h) in screens) {
            val left = Plan.of(w.dp, h.dp, true)
            val right = Plan.of(w.dp, h.dp, true, railOnRight = true)
            assertEquals(left.parts.map { (n, r) -> n to listOf(plan(left.width - r.right), r.top, plan(left.width - r.left), r.bottom) }, right.parts.map { (n, r) -> n to listOf(plan(r.left), r.top, plan(r.right), r.bottom) })
        }
    }

    private fun plan(x: Float) = Math.round(x * 10) / 10f
}
