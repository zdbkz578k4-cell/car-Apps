package app.darb.car.ui.cockpit

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.ui.DrawnScreen
import app.darb.car.ui.called
import app.darb.car.ui.words
import java.util.TimeZone
import net.prototux.aare.R
import net.prototux.aare.car.ProjectionLayout
import net.prototux.aare.host.templates.RenderTemplate
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.theme.OverMap
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A navigation app's map fills the screen, the rail, the small gauge and the player lie on it, and none is in another's way. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w1280dp-h720dp-land-mdpi", application = android.app.Application::class)
class MapFillsTheScreenTest {
    private val zone = TimeZone.getDefault()
    @Before fun inRiyadh() { TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh")); LibraryNow.set(Section.QURAN) }
    @After fun back() { TimeZone.setDefault(zone); LibraryNow.set(null) }

    private val screens = listOf(1280 to 720, 800 to 480, 914 to 549, 1280 to 480, 1920 to 720, 1536 to 598, 1920 to 640, 1024 to 768, 720 to 1280)
    private val asked = mutableListOf<String>()
    private val app = NavHostStandIn(night = true, ImageBitmap(8, 8))

    private fun map(w: Int, h: Int, look: String, arabic: Boolean = true, right: Boolean = false, speed: Int? = 96, plays: Boolean = true, frame: ProjectionLayout = frame(w, h), hidden: Boolean = false): DrawnScreen<ComponentActivity> {
        val state = cockpitState(look).apply { screen = CarScreen.App("maps"); railOnRight = right; hideBar = hidden; if (!plays) nowPlaying = null }
        app.visible = null; app.clicks = 0; app.clicked = null; asked.clear()
        return cockpit(w, h, state, DrawnScreen.actions { what, _ -> asked += what }, { speed }, arabic, frame = frame) { _, m -> OverMap { RenderTemplate(remember { routeTemplate(EVENING) }, app, m) } }
    }

    private fun DrawnScreen<*>.at(name: String): SemanticsNode = nodes().last { it.words == name || it.called == name }
    private fun DrawnScreen<*>.button(name: String): SemanticsNode = generateSequence(at(name)) { it.parent }.first { SemanticsActions.OnClick in it.config }

    @Test fun `the app knows what of its map can be seen, and nothing lies on its cards`() = readable(screens) { w, h -> frame(w, h) }

    @Test fun `nor where the car keeps a round end of its screen free`() = readable(listOf(1280 to 720, 914 to 549, 1536 to 598, 1920 to 640, 720 to 1280)) { w, h -> frame(w, h, top = 34, right = 88) }

    @Test fun `nor where it keeps every side free`() = readable(listOf(1280 to 720, 1536 to 598, 720 to 1280)) { w, h -> frame(w, h, 24, 30, 60, 18) }

    private fun readable(screens: List<Pair<Int, Int>>, frameOf: (Int, Int) -> ProjectionLayout) {
        for ((w, h) in screens) for (look in listOf(Look.CITY, Look.TITANIUM)) for (arabic in listOf(true, false)) for (right in listOf(false, true)) {
            val name = "$w x $h $look${if (arabic) "" else ", from left to right"}${if (right) ", driver on the right" else ""}"
            val frame = frameOf(w, h)
            val page = Rect(frame.insetLeft.toFloat(), frame.insetTop.toFloat(), (w - frame.insetRight).toFloat(), (h - frame.insetBottom).toFloat())
            map(w, h, look, arabic, right, frame = frame).use { screen ->
                val play = screen.button(screen.activity.getString(R.string.media_action_pause)).boundsInRoot
                val gauge = screen.at("96 ${screen.activity.getString(R.string.darb_kmh)}").boundsInRoot.let { Rect(it.center, it.width / 2 * Dial.RIM / 260f) }
                val rail = screen.button(screen.activity.getString(R.string.darb_sign_quran)).boundsInRoot
                val theirs = listOf("طريق البحر", "شارع النخيل", "إنهاء").map { it to screen.at(it).boundsInRoot } + ("the arrival" to screen.nodes().last { it.words.orEmpty().startsWith("6:34") }.boundsInRoot)
                val ours = listOf("play" to play, "gauge" to gauge, "rail" to rail)
                for ((what, at) in ours) for ((other, there) in theirs) assertFalse("$name: $what $at on $other $there", at.overlaps(there))
                val seen = app.visible!!
                for ((what, at) in ours + theirs) assertFalse("$name: $what $at on what the app takes for free, $seen", at.deflate(1f).overlaps(seen))
                assertTrue("$name: enough of the map to see, $seen", seen.width >= page.width * .4f && seen.height >= page.height * .4f)
                // The map goes on to the edge of the screen, and that's all that does.
                for ((what, at) in ours + theirs + ("what the app takes for free" to seen)) assertTrue("$name: $what $at in $page", page.inflate(1f).run { contains(at.topLeft) && contains(at.bottomRight) })
            }
        }
    }

    @Test fun `a touch on what lies on the map isn't one on the map`() = map(1280, 720, Look.CITY).use { screen ->
        val home = screen.activity.getString(R.string.darb_sign_home)
        screen.press(screen.button(home)); assertEquals(listOf("goHome"), asked.toList()); asked.clear()
        screen.press(screen.button(screen.activity.getString(R.string.media_action_pause))); assertEquals(listOf("mediaPlayPause"), asked.toList()); asked.clear()
        screen.press(screen.button(screen.activity.getString(R.string.media_action_next))); assertEquals(listOf("mediaNext"), asked.toList()); asked.clear()
        screen.press(screen.button("سورة الكهف")); assertEquals(listOf("openApp"), asked.toList()); asked.clear()
        screen.press(screen.at("96 ${screen.activity.getString(R.string.darb_kmh)}")); assertEquals(emptyList<String>(), asked.toList())
        assertEquals("none of them reached the app", 0, app.clicks)
        screen.press(app.visible!!.center)
        // It could have been the first of two: that's waited for by the clock on the wall.
        for (i in 0 until 60) { if (app.clicks > 0) break; Thread.sleep(50); screen.settle() }
        assertEquals("a touch on the map did", 1, app.clicks)
    }

    @Test fun `a touch at the very edge of the screen is one on the map there`() {
        for (hidden in listOf(false, true)) map(1536, 598, Look.CITY, frame = frame(1536, 598, left = 20, top = 34, right = 88), hidden = hidden).use { screen ->
            screen.nodes()
            val seen = app.visible!!
            assertTrue("$seen", seen.left >= 20 && seen.top >= 34 && seen.right <= 1536 - 88)
            for (at in listOf(Offset(1530f, 300f), Offset(900f, 6f))) {
                app.clicks = 0
                screen.press(at)
                for (i in 0 until 60) { if (app.clicks > 0) break; Thread.sleep(50); screen.settle() }
                assertEquals("bar hidden: $hidden, $at", at, app.clicked)
            }
        }
    }

    @Test fun `what has nothing to say leaves the map free`() {
        val both = map(1280, 720, Look.TITANIUM).use { it.nodes(); app.visible!! }
        map(1280, 720, Look.TITANIUM, speed = null, plays = false).use { screen ->
            val names = screen.nodes().mapNotNull { it.called ?: it.words }
            assertFalse(names.any { it.endsWith(screen.activity.getString(R.string.darb_kmh)) })
            assertFalse(screen.activity.getString(R.string.media_action_pause) in names)
            assertTrue("${app.visible} is more than $both", app.visible!!.run { width * height } > both.width * both.height)
        }
        map(1280, 720, Look.TITANIUM, plays = false).use { screen -> assertTrue(screen.nodes().any { it.called?.startsWith("96") == true }) }
        map(1280, 720, Look.TITANIUM, speed = null).use { screen -> screen.button(screen.activity.getString(R.string.media_action_pause)) }
    }
}
