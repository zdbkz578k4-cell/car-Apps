package app.darb.car.ui.cockpit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import app.darb.car.drive.Trip
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.ui.DrawnScreen
import app.darb.car.ui.called
import app.darb.car.ui.layout
import app.darb.car.ui.words
import java.util.TimeZone
import net.prototux.aare.R
import net.prototux.aare.ui.car.CarAppEntry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The cockpit's home screen under a finger: each thing does what it says, and is big enough to be hit. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w800dp-h480dp-land-mdpi", application = android.app.Application::class)
class CockpitTouchTest {
    private val zone = TimeZone.getDefault()
    @Before fun inRiyadh() { TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh")); LibraryNow.set(Section.QURAN); LibraryNow.show(Section.PODCAST) }
    @After fun back() { TimeZone.setDefault(zone); LibraryNow.set(null); LibraryNow.show(null) }

    private fun button(node: SemanticsNode): SemanticsNode = generateSequence(node) { it.parent }.first { SemanticsActions.OnClick in it.config }

    @Test fun `each thing does what it says, in both looks`() {
        for ((look, night) in listOf(Look.CITY to true, Look.TITANIUM to false)) {
            val asked = mutableListOf<String>()
            val actions = DrawnScreen.actions { what, of -> asked += if (of is CarAppEntry) "$what ${of.id}" else if (of != null) "$what $of" else what }
            cockpit(800, 480, cockpitState(look, night), actions).use { screen ->
                fun s(id: Int) = screen.activity.getString(id)
                val wanted = mapOf(
                    s(R.string.media_action_previous) to "mediaPrevious", s(R.string.media_action_pause) to "mediaPlayPause", s(R.string.media_action_next) to "mediaNext",
                    s(if (night) R.string.darb_day_colors else R.string.darb_night_colors) to "switchDayNight",
                    s(R.string.darb_sign_home) to "goHome", s(R.string.darb_sign_quran) to "openSection QURAN", s(R.string.darb_sign_library) to "openSection PODCAST",
                    s(R.string.darb_sign_maps) to "openMaps", s(R.string.darb_sign_phone) to "openApp calls",
                    s(R.string.darb_sign_apps) to "openLauncher", s(R.string.darb_sign_voice) to "assistant", "الإشعارات" to "openApp notifications",
                    "محمود خليل الحصري" to "openApp ${LibraryNow.APP_ID}",
                    "قول على قول" to "playFromLibrary adab/1/12", "بودكاست أسمار" to "playFromLibrary podcast/2/108",
                    "إذاعة القرآن" to "playFromLibrary radio/1", "بودكاست سمر" to "playFromLibrary podcast/2",
                )
                val done = wanted.mapValues { (name, _) ->
                    asked.clear()
                    val shown = screen.nodes().filter { it.words == name || it.called == name }
                    assertTrue("$name is on the screen", shown.isNotEmpty())
                    screen.press(button(shown.last()))
                    asked.joinToString()
                }
                assertEquals(look, wanted, done)
            }
        }
    }

    @Test fun `the arrows turn the gauge from the speed to the trip, the time and round again`() {
        for (arabic in listOf(true, false)) cockpit(1280, 720, cockpitState(Look.TITANIUM), arabic = arabic, trip = Trip(126_400.0, 102 * 60_000L, 102 * 60_000L, 1)).use { screen ->
            fun s(id: Int, vararg with: Any) = screen.activity.getString(id, *with)
            fun shown() = screen.nodes().mapNotNull { it.called }
            val pages = listOf("96 ${s(R.string.darb_kmh)}", listOf(s(R.string.darb_trip_rest_in, "18"), "126 ${s(R.string.darb_trip_in, s(R.string.darb_unit_km), "1:42")}", s(R.string.darb_trip_average, "74")).joinToString("، "), "6:12")
            fun turn(arrow: Int) { val at = screen.nodes().last { it.called == s(arrow) }; screen.press(button(at)) }
            assertTrue(pages[0] in shown())
            for (page in listOf(1, 2, 0)) { turn(R.string.darb_gauge_next); assertTrue("${pages[page]} in ${shown()}", pages[page] in shown()) }
            for (page in listOf(2, 1, 0)) { turn(R.string.darb_gauge_previous); assertTrue("back to ${pages[page]}", pages[page] in shown()) }
            // The next page is where the next word is.
            val (next, previous) = listOf(R.string.darb_gauge_next, R.string.darb_gauge_previous).map { id -> screen.nodes().last { it.called == s(id) }.boundsInRoot.center.x }
            assertEquals("arabic: $arabic", arabic, next < previous)
        }
    }

    @Test fun `what isn't known has no page`() {
        val trip = Trip(500.0, 40_000, 40_000, 1)
        fun arrows(speed: Int?, trip: Trip?) = cockpit(800, 480, cockpitState(Look.CITY), speed = { speed }, trip = trip).use { screen ->
            val time = screen.nodes().any { it.called == "6:12" }
            val next = screen.nodes().lastOrNull { it.called == screen.activity.getString(R.string.darb_gauge_next) }
            next?.let { screen.press(button(it)) }
            Triple(time, next != null, screen.nodes().mapNotNull { it.called }.firstOrNull { "0.5" in it })
        }
        assertEquals("neither: the time, and nothing to turn to", Triple(true, false, null), arrows(null, null))
        assertEquals("in a tunnel the time comes first", true to true, arrows(null, trip).let { it.first to it.second })
        assertEquals("a trip too short for an average has none", "هذه الرحلة، 0.5 كم في 0 د", arrows(96, trip).third)
    }

    @Test fun `what plays is kept with one touch`() {
        val asked = mutableListOf<String>()
        val state = cockpitState(Look.CITY).apply { shelf = shelf!!.copy(canKeep = "quran/1/18") }
        cockpit(1280, 720, state, DrawnScreen.actions { what, of -> asked += "$what $of" }).use { screen ->
            screen.press(button(screen.nodes().last { it.words == screen.activity.getString(R.string.darb_kept_add) }))
            assertEquals(listOf("keepAtHand quran/1/18"), asked)
        }
    }

    @Test fun `it can be hit and read`() {
        for ((w, h) in listOf(800 to 480, 1024 to 600, 1280 to 720, 1920 to 720, 1536 to 598, 1920 to 640, 720 to 1280)) for ((look, arabic) in listOf(Look.CITY to true, Look.TITANIUM to true, Look.CITY to false)) {
            val name = "$w x $h $look${if (arabic) "" else " in English"}"
            cockpit(w, h, cockpitState(look), arabic = arabic).use { screen ->
                val nodes = screen.nodes()
                val buttons = nodes.filter { SemanticsActions.OnClick in it.config }
                fun said(n: SemanticsNode): List<String> = listOfNotNull(n.words ?: n.called) + n.children.flatMap(::said)
                // Compose takes a finger beside something smaller than 48 dp for one on it, so that much is each one's own.
                assertEquals("$name: too small to hit", emptyList<String>(), buttons.filter { it.size.width < 40 || it.size.height < 40 }.map { "${said(it)} ${it.size}" })
                val alone = buttons.filter { it.children.none { c -> SemanticsActions.OnClick in c.config } }.map { it to it.boundsInRoot }
                for ((i, a) in alone.withIndex()) for (b in alone.drop(i + 1)) {
                    if (a.second.contains(b.second.center) || b.second.contains(a.second.center)) continue
                    assertTrue("$name: ${said(a.first)} and ${said(b.first)} are too close", (a.second.center - b.second.center).getDistance() >= 46)
                }
                val texts = nodes.mapNotNull { n -> n.layout?.let { n to it } }
                // The badge's number and the maker's name on the dial are no reading.
                assertEquals("$name: too small to read", emptyList<String>(), texts.filter { (n, l) -> n.words !in listOf("2", screen.activity.getString(R.string.app_name)) && l.layoutInput.style.fontSize.value < 12 }
                    .map { (n, l) -> "${n.words} ${l.layoutInput.style.fontSize}" })
                assertEquals("$name: cut short", emptyList<String?>(), texts.filter { (_, l) -> (0 until l.lineCount).any(l::isLineEllipsized) }.map { it.first.words })
            }
        }
    }
}
