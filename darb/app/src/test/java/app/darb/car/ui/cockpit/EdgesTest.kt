package app.darb.car.ui.cockpit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.LayoutDirection
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.ui.DrawnScreen
import app.darb.car.ui.Edges
import app.darb.car.ui.called
import app.darb.car.ui.words
import java.util.TimeZone
import kotlin.math.abs
import net.prototux.aare.R
import net.prototux.aare.car.ProjectionLayout
import net.prototux.aare.car.calibration.CalState
import net.prototux.aare.ui.car.CalibrationPicture
import net.prototux.aare.ui.car.CarCall
import net.prototux.aare.ui.car.CarScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A car whose screen has a round end or a sloping top asks to keep it free: the picture goes on into it, nothing else, and on the side it means. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w1536dp-h598dp-land-mdpi", application = android.app.Application::class)
class EdgesTest {
    private val zone = TimeZone.getDefault()
    @Before fun inRiyadh() { TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh")); LibraryNow.set(Section.QURAN) }
    @After fun back() { TimeZone.setDefault(zone); LibraryNow.set(null) }

    private val screens = listOf(1536 to 598, 1920 to 640, 1280 to 720, 800 to 480, 720 to 1280)
    private fun page(f: ProjectionLayout) = Rect(f.padLeft.toFloat(), f.padTop.toFloat(), (f.width - f.padRight).toFloat(), (f.height - f.padBottom).toFloat())
    private val SemanticsNode.pressed get() = SemanticsActions.OnClick in config

    @Test fun `what's touched and read stays on the side the car leaves, in Arabic as in English`() {
        for ((w, h) in screens) for (look in listOf(Look.CITY, Look.TITANIUM)) for (arabic in listOf(true, false)) for (right in listOf(false, true)) {
            // A round right end under a sloping top; then a picture that the car cuts on the left as well.
            for (frame in listOf(frame(w, h, top = 34, right = 88), ProjectionLayout(w, h, 40, 0, 0, 24, insetRight = 60))) {
                val name = "$w x $h $look${if (arabic) "" else ", from left to right"}${if (right) ", driver on the right" else ""}: $frame"
                cockpit(w, h, cockpitState(look).apply { railOnRight = right }, arabic = arabic, frame = frame).use { screen ->
                    val page = page(frame)
                    val nodes = screen.nodes().filter { (it.pressed || !it.words.isNullOrBlank()) && it.boundsInRoot.width > 0 }
                    for (node in nodes) assertTrue("$name: ${node.words ?: node.called} ${node.boundsInRoot} in $page", page.inflate(1f).run { node.boundsInRoot.let { contains(it.topLeft) && contains(it.bottomRight) } })
                    // And it uses all of that: nothing is kept free on the wrong side.
                    val buttons = nodes.filter { it.pressed }.map { it.boundsInRoot }
                    val (from, to) = buttons.minOf { it.left } - page.left to page.right - buttons.maxOf { it.right }
                    assertTrue("$name: $from from the left, $to from the right", from < w * .04f && to < w * .04f)
                }
            }
        }
    }

    @Test fun `the look's picture goes on to the very edge, on the home screen and beside an app`() {
        for ((w, h) in screens) for ((look, night) in listOf(Look.CITY to true, Look.CITY to false, Look.TITANIUM to true, Look.TITANIUM to false)) for (right in listOf(false, true)) {
            val frame = frame(w, h, left = 20, top = 34, right = 88, bottom = 16)
            for (home in listOf(true, false)) {
                val name = "$w x $h $look ${if (night) "by night" else "by day"}${if (right) ", driver on the right" else ""}, ${if (home) "home" else "an app"}"
                val state = cockpitState(look, night).apply { railOnRight = right; if (!home) screen = CarScreen.App(LibraryNow.APP_ID) }
                var behind: Behind? = null
                cockpit(w, h, state, frame = frame, map = { _, m -> behind = LocalBehind.current; Box(m) }, app = { _, m -> behind = LocalBehind.current; Box(m) }).use { screen ->
                    val picture = screen.picture()
                    behind?.let { b ->
                        assertEquals(name, Edges(20, 34, 88, 16), b.edges)
                        // Laid out within the page, whose corner is at the frame's insets.
                        val plate = Rect(b.left + 20, b.top + 34, b.left + 20 + b.width, b.top + 34 + b.height)
                        assertTrue("$name: $plate on $w x $h", plate.left <= .5f && plate.top <= .5f && plate.right >= w - .5f && plate.bottom >= h - .5f)
                    } ?: assertTrue(name, home)
                    // No line where the page ends: what lies on both sides of it is one picture.
                    fun far(a: Int, b: Int) = (0..16 step 8).maxOf { abs((a shr it and 255) - (b shr it and 255)) }
                    val across = (0..40).map { 34 + (h - 34 - 16 - 1) * it / 40 }.map { y -> far(picture.getPixel(w - 88 - 2, y), picture.getPixel(w - 88 + 1, y)) }
                    val along = (0..40).map { 20 + (w - 20 - 88 - 1) * it / 40 }.map { x -> far(picture.getPixel(x, 34 - 2), picture.getPixel(x, 34 + 1)) }
                    assertTrue("$name: at the right end $across", across.sorted()[20] <= 12)
                    assertTrue("$name: at the top $along", along.sorted()[20] <= 12)
                }
            }
        }
    }

    @Test fun `the edges are the car's insets, in the pixels the interface is laid out in`() {
        val frame = ProjectionLayout(1920, 1080, 0, 180, 0, 180, 10, 20, 100, 0)
        assertEquals(Edges(10, 20, 100, 0), Edges.of(frame, 1f))
        assertEquals("pixels wider than high", Edges(12, 20, 120, 0), Edges.of(frame, 1.2f))
        assertEquals("pixels higher than wide", Edges(10, 25, 100, 0), Edges.of(frame, .8f))
        assertTrue(Edges.of(ProjectionLayout(1280, 720, 0, 100, 0, 100), 1f).none)
        assertFalse(Edges.of(frame, 1f).none)
    }

    @Test fun `the calibration's number stands in the target it counts, in Arabic as in English`() {
        for (way in listOf(LayoutDirection.Rtl, LayoutDirection.Ltr)) for (at in listOf(.1 to .15, .9 to .15, .9 to .85, .1 to .85)) {
            RuntimeEnvironment.setQualifiers("w800dp-h480dp-land-mdpi")
            DrawnScreen.car { CompositionLocalProvider(LocalLayoutDirection provides way) { CalibrationPicture(CalState.Target(2, at, retry = false), Modifier.fillMaxSize()) } }.use { screen ->
                val number = screen.nodes().single { it.words == "3" }.boundsInRoot.center
                assertTrue("$way $at: $number", (number - Offset(800 * at.first.toFloat(), 480 * at.second.toFloat())).getDistance() < 2f)
            }
        }
    }

    @Test fun `what's dragged goes with the finger, in Arabic as in English`() {
        for (arabic in listOf(true, false)) {
            // The strip of a call.
            val moved = Offset(180f, 90f)
            cockpit(1280, 720, cockpitState(Look.CITY).apply { call = CarCall(ringing = false, "سارة", System.currentTimeMillis()) }, arabic = arabic).use { screen ->
                fun strip() = screen.nodes().single { it.words.orEmpty().contains("سارة") }.boundsInRoot.center
                val before = strip()
                screen.drag(before, moved)
                val way = strip() - before
                assertTrue("Arabic $arabic: the strip went $way", (way - moved).getDistance() < 24f)
            }
            // The button that stands for the hidden rail: at the driver's side, where the rail was.
            for (right in listOf(false, true)) {
                val state = cockpitState(Look.CITY).apply { screen = CarScreen.App(LibraryNow.APP_ID); hideBar = true; railOnRight = right }
                val put = mutableListOf<Any?>()
                cockpit(1280, 720, state, DrawnScreen.actions { what, to -> if (what == "moveBarButton") put += to }, arabic = arabic).use { screen ->
                    val button = screen.nodes().single { it.called == screen.activity.getString(R.string.bar_reveal) }.boundsInRoot
                    assertTrue("Arabic $arabic, driver on the right $right: $button", if (right) button.right > 1240 else button.left < 40)
                    screen.drag(button.center, Offset(if (right) -400f else 400f, 60f), held = true)
                    val share = put.single() as Float
                    // It has the width less itself and its margins to move in, and counts from the left.
                    val room = 1280 - button.width - 32
                    assertEquals("Arabic $arabic, driver on the right $right", if (right) 1 - 400 / room else 400 / room, share, .02f)
                }
            }
        }
    }
}
