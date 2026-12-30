package app.darb.car.ui.cockpit

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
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
    @Before fun inRiyadh() { TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh")); LibraryNow.set(Section.QURAN) }
    @After fun back() { TimeZone.setDefault(zone); LibraryNow.set(null) }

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
                    s(R.string.darb_sign_quran) to "openSection QURAN", s(R.string.darb_sign_podcast) to "openSection PODCAST",
                    s(R.string.darb_sign_radio) to "openSection RADIO", s(R.string.darb_sign_maps) to "openMaps", s(R.string.darb_sign_phone) to "openApp calls",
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

    @Test fun `the arrows turn the gauge from the speed to the time and back`() = cockpit(1280, 720, cockpitState(Look.TITANIUM)).use { screen ->
        fun says(what: String) = screen.nodes().any { it.called == what }
        val speed = "96 ${screen.activity.getString(R.string.darb_kmh)}"
        assertTrue(says(speed))
        for (arrow in listOf(R.string.darb_gauge_next, R.string.darb_gauge_previous)) {
            screen.press(button(screen.nodes().last { it.called == screen.activity.getString(arrow) }))
            assertTrue("the time after $arrow", says("6:12") == (arrow == R.string.darb_gauge_next))
        }
        assertTrue(says(speed))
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
        for ((w, h) in listOf(800 to 480, 1024 to 600, 1280 to 720, 1920 to 720, 720 to 1280)) for ((look, arabic) in listOf(Look.CITY to true, Look.TITANIUM to true, Look.CITY to false)) {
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
