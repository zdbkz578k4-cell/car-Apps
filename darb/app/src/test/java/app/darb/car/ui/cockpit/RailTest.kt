package app.darb.car.ui.cockpit

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.ui.contrast
import app.darb.car.ui.layout
import app.darb.car.ui.words
import java.util.TimeZone
import net.prototux.aare.R
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.theme.CarThemes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The rail's seven places: always where they were, always big enough, and the one that's shown is lit. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w800dp-h480dp-land-mdpi", application = android.app.Application::class)
class RailTest {
    private val zone = TimeZone.getDefault()
    @Before fun inRiyadh() { TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh")); LibraryNow.set(Section.QURAN) }
    @After fun back() { TimeZone.setDefault(zone); LibraryNow.set(null); LibraryNow.show(null) }

    private val names = listOf(R.string.darb_sign_home, R.string.darb_sign_quran, R.string.darb_sign_library, R.string.darb_sign_maps, R.string.darb_sign_phone, R.string.darb_sign_apps, R.string.darb_sign_voice)

    @Test fun `the places keep their spots on every page, and the one shown is lit`() {
        val library = CarScreen.App(LibraryNow.APP_ID)
        val pages = listOf(
            Triple(CarScreen.Dashboard, null, R.string.darb_sign_home), Triple(library, Section.QURAN, R.string.darb_sign_quran),
            Triple(library, Section.PODCAST, R.string.darb_sign_library), Triple(library, Section.ADAB, R.string.darb_sign_library), Triple(library, Section.RADIO, R.string.darb_sign_library),
            Triple(CarScreen.App("maps"), null, R.string.darb_sign_maps), Triple(CarScreen.App("calls"), null, R.string.darb_sign_phone),
            Triple(CarScreen.Launcher, null, R.string.darb_sign_apps), Triple(CarScreen.App("notifications"), null, R.string.darb_sign_apps),
        )
        for ((w, h) in listOf(800 to 480, 1024 to 600, 1280 to 720, 1280 to 480, 1024 to 768, 1920 to 720, 1536 to 598, 1920 to 640, 720 to 1280)) for (arabic in listOf(true, false)) for (right in listOf(false, true)) {
            val state = cockpitState(if (right) Look.TITANIUM else Look.CITY).apply { railOnRight = right }
            cockpit(w, h, state, arabic = arabic).use { screen ->
                var spots: List<Rect>? = null
                for ((page, section, lit) in pages) {
                    LibraryNow.show(section); state.screen = page; screen.settle()
                    val name = "$w x $h${if (arabic) "" else " in English"}${if (right) ", driver on the right" else ""}: $page $section"
                    val nodes = screen.nodes()
                    // Along the bottom there's no room for the time but under the way home.
                    val cells = names.map { id ->
                        val word = if (id == R.string.darb_sign_home && h > w && page != CarScreen.Dashboard) "6:12" else screen.activity.getString(id)
                        val label = nodes.last { it.words == word && it.button?.config?.contains(SemanticsProperties.Selected) == true }
                        assertTrue("$name: $word is whole", label.layout!!.let { l -> (0 until l.lineCount).none(l::isLineEllipsized) })
                        label.button!!
                    }
                    assertEquals("$name: lit", listOf(screen.activity.getString(lit)), names.zip(cells).filter { it.second.config.getOrNull(SemanticsProperties.Selected) == true }.map { screen.activity.getString(it.first) })
                    val at = cells.map { it.boundsInRoot }
                    if (spots == null) spots = at else assertEquals("$name: moved", spots, at)
                    for (cell in at) assertTrue("$name: ${cell.width} x ${cell.height} is small for a finger", cell.width >= 52 && cell.height >= 52)
                    // The time is said once on every page.
                    assertEquals("$name: the time", 1, nodes.count { it.words == "6:12" })
                }
            }
        }
    }

    @Test fun `while the assistant listens it's the one that's lit`() {
        val state = cockpitState(Look.CITY).apply { listening = true }
        cockpit(1280, 720, state).use { screen ->
            val lit = screen.nodes().filter { it.config.getOrNull(SemanticsProperties.Selected) == true }
            assertEquals(1, lit.size)
            val voice = screen.activity.getString(R.string.darb_sign_voice)
            assertEquals(lit.single().id, screen.nodes().last { it.words == voice }.button!!.id)
        }
    }

    @Test fun `without a phone app there's no button that does nothing`() {
        val state = cockpitState(Look.CITY).apply { apps.removeAll { it.id == "calls" } }
        cockpit(800, 480, state).use { screen -> assertTrue(screen.nodes().none { it.words == screen.activity.getString(R.string.darb_sign_phone) }) }
    }

    @Test fun `the library leads to where one was, the Quran aside`() {
        LibraryNow.show(Section.RADIO); assertEquals(Section.RADIO, LibraryNow.beside)
        LibraryNow.show(Section.QURAN); assertEquals(Section.RADIO, LibraryNow.beside)
        LibraryNow.show(null); assertEquals(Section.RADIO, LibraryNow.beside)
        LibraryNow.show(Section.PODCAST); assertEquals(Section.PODCAST, LibraryNow.beside)
    }

    @Test fun `what's written on the lamp can be read`() {
        for (name in listOf(Look.CITY, Look.TITANIUM)) for (night in listOf(true, false)) {
            val look = Look.of(CarThemes.byId(name), night)
            val lamp = (look.lit as Slanted).stops
            // The symbol is over the lamp's middle, the word under it.
            for (t in 12..88) contrast(colorAt(lamp, t / 100f), look.litInk).let { assertTrue("$name, night: $night, $t % down: $it", it >= if (t < 59) 3f else 4.5f) }
        }
    }

    private val SemanticsNode.button: SemanticsNode? get() = generateSequence(this) { it.parent }.firstOrNull { SemanticsActions.OnClick in it.config }
}
