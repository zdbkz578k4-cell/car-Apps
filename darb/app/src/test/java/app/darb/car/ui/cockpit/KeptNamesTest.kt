package app.darb.car.ui.cockpit

import androidx.compose.ui.text.TextLayoutResult
import app.darb.car.library.ArabicTexts
import app.darb.car.library.Entry
import app.darb.car.library.HomeItem
import app.darb.car.library.Places
import app.darb.car.library.Quran
import app.darb.car.library.QuranShelf
import app.darb.car.library.RadioShelf
import app.darb.car.library.Section
import app.darb.car.library.Show
import app.darb.car.library.ShowsShelf
import app.darb.car.library.Station
import app.darb.car.ui.called
import app.darb.car.ui.layout
import app.darb.car.ui.words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The names on the small tiles of what's kept at hand: whatever of the library is kept, its name can be read. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class KeptNamesTest {
    /** Everything that can be kept, by its name: the surahs, the stations, the podcasts and the books. */
    private val names: List<HomeItem> = run {
        val lists = File("src/main/assets/darb")
        val places = Places()
        val shows = Show.parse(File("../../adab/app/src/main/assets/catalog.json").readText())
        val quran = QuranShelf(Quran.parse(File(lists, "reciters.json").readText(), File(lists, "suwar.json").readText())!!, places, ArabicTexts) { false }
        val radio = RadioShelf(Station.parse(File(lists, "radios.json").readText())!!, places, ArabicTexts)
        fun all(id: String, of: (String) -> List<Entry>?): List<Entry> = of(id).orEmpty().flatMap { if (it.plays) listOf(it) else all(it.id, of) }
        val surahs = all(Section.QURAN.id, quran::list).distinctBy { it.title }.map { HomeItem(it.id, Section.QURAN, it.title, null, null) }
        val stations = all(Section.RADIO.id, radio::list).distinctBy { it.title }.map { HomeItem(it.id, Section.RADIO, it.title, null, null) }
        val series = listOf(Section.PODCAST, Section.ADAB).flatMap { s -> ShowsShelf(s, shows, places, ArabicTexts).list(s.id).orEmpty().filter { !it.plays }.map { HomeItem(it.id, s, it.title, null, null) } }
        surahs + stations + series
    }

    /** What's wrong with how [r] shows [name]: a line that ends inside a word, or a word that's cut. */
    private fun wrong(name: String, r: TextLayoutResult): String? {
        val text = r.layoutInput.text.text
        val broken = (0 until r.lineCount - 1).map { r.getLineEnd(it) }.any { text[it - 1].isLetter() && text[it].isLetter() }
        val whole = text.removeSuffix("…")
        return when {
            broken -> "$name: a word on two lines"
            r.isLineEllipsized(r.lineCount - 1) || r.getLineBottom(r.lineCount - 1) > r.size.height + 1 -> "$name: cut"
            !name.startsWith(whole) || name.getOrNull(whole.length)?.isLetterOrDigit() == true -> "$name: written $text"
            else -> null
        }
    }

    /** What stands on the tiles of a [w] by [h] screen for each of [names], three at a time, by the name it stands for. */
    private fun shown(w: Int, h: Int): Map<HomeItem, TextLayoutResult> = cockpitState(Look.CITY).let { state ->
        cockpit(w, h, state).use { screen ->
            names.chunked(3).filter { it.size == 3 }.flatMap { three ->
                state.shelf = state.shelf!!.copy(atHand = three)
                val written = screen.nodes().filter { node -> node.words != null && generateSequence(node) { it.parent }.any { up -> up.called in three.map { it.title } } }
                assertEquals("a name on each tile", 3, written.size)
                three.zip(written.map { it.layout!! })
            }.toMap()
        }
    }

    @Test fun `no name is cut inside a word, on a big screen and on the smallest`() {
        assertEquals("the surahs, the stations, the podcasts and the books", 325, names.size)
        for ((size, most) in listOf((1280 to 720) to 3, (800 to 480) to 36)) {
            val shown = shown(size.first, size.second)
            assertEquals(emptyList<String>(), shown.mapNotNull { (item, r) -> wrong(item.short, r) })
            val shortened = shown.filter { (item, r) -> r.layoutInput.text.text != item.short }.keys.map { it.short }
            assertTrue("$size leaves words out of ${shortened.size} names: $shortened", shortened.size <= most)
            assertTrue("the surahs' names are whole", shortened.none { it.startsWith("سورة ") && '-' !in it })
        }
    }
}
