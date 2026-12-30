package app.darb.car.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What the home screen offers of the library, with the lists the app carries; and what the listener keeps at hand. */
class HomeShelfTest {
    private class Paper(var text: String? = null) : Places.Store {
        override fun read() = text
        override fun write(text: String) { this.text = text }
    }

    private val places = Places()
    private val kept = Kept()
    private val shows = Show.parse(File("../../adab/app/src/main/assets/catalog.json").readText())
    private val library = File("src/main/assets/darb").let { lists ->
        val quran = Quran.parse(File(lists, "reciters.json").readText(), File(lists, "suwar.json").readText())!!
        Library(listOf(QuranShelf(quran, places, ArabicTexts) { false }, ShowsShelf(Section.PODCAST, shows, places, ArabicTexts),
            ShowsShelf(Section.ADAB, shows, places, ArabicTexts), RadioShelf(Station.parse(File(lists, "radios.json").readText())!!, places, ArabicTexts)), ArabicTexts)
    }
    private fun shelf(playing: String? = null) = HomeShelf.of(library, places, kept, playing)
    private fun parts(show: Int, section: Section = Section.PODCAST) = library.list(library.list(section.id)!!.filter { !it.plays }[show].id)!!
    private val minute = 60_000L

    @Test fun `whoever has just come finds something everywhere`() {
        val first = shelf()
        assertFalse(first.begun)
        assertFalse(first.chosen)
        assertNull(first.canKeep)
        assertEquals(2, first.goOn.size)
        assertEquals(listOf(Section.QURAN, Section.RADIO, Section.PODCAST), first.atHand.map { it.section })
        assertEquals("سورة الكهف", first.atHand[0].title)
        for (item in first.goOn + first.atHand) assertTrue("${item.id} plays", library.queue(item.id) != null || library.entry(item.id)?.let(library::plays) != null)
    }

    @Test fun `what was left unfinished comes first, each show once`() {
        val (a, b) = parts(0) to parts(1)
        places.save(a[0].id, 10 * minute, 60 * minute)
        places.save(b[4].id, 20 * minute, 60 * minute)
        places.save(a[3].id, 45 * minute, 60 * minute)
        val now = shelf()
        assertTrue(now.begun)
        assertEquals(listOf(a[3].id, b[4].id), now.goOn.map { it.id })
        assertEquals("by the show's own name", library.entry(Kept.of(a[3].id))!!.title, now.goOn[0].title)
        assertEquals(.75f, now.goOn[0].heard!!, .001f)
        assertEquals(15 * minute, now.goOn[0].leftMs)
    }

    @Test fun `neither what plays, nor a station, nor a short surah is offered to go on with`() {
        places.save("radio/1", 50 * minute, 0)
        places.save(library.search("سورة الملك").first { it.plays }.id, 4 * minute, 7 * minute)
        assertFalse(shelf().begun)
        val part = parts(0)[2].id
        places.save(part, 10 * minute, 60 * minute)
        assertTrue(shelf().begun)
        assertFalse("it plays now", shelf(part).begun)
        assertTrue(shelf(part).goOn.none { Kept.of(it.id) == Kept.of(part) })
    }

    @Test fun `the heart keeps a show whole, a surah as it's recited, the newest first`() {
        val part = parts(0)[2].id
        val surah = library.search("سورة يوسف").first { it.plays }.id
        assertEquals(Kept.of(part), shelf(part).canKeep)
        for (id in listOf(part, surah, "radio/1")) assertTrue(kept.toggle(Kept.of(id)))
        val now = shelf(part)
        assertTrue(now.chosen)
        assertNull("kept already", now.canKeep)
        assertEquals(listOf("radio/1", surah, Kept.of(part)), now.atHand.map { it.id })
        assertFalse(kept.toggle(surah))
        assertEquals(listOf("radio/1", Kept.of(part)), shelf().atHand.map { it.id })
    }

    @Test fun `what's kept is on paper, and what can't be read there is left out`() {
        val paper = Paper("podcast/a\n\nnonsense\nquran/s/102/18\n podcast/a \nquran\n")
        val from = Kept(paper)
        assertEquals(listOf("podcast/a", "quran/s/102/18"), from.all())
        from.toggle("radio/1")
        assertEquals(listOf("radio/1", "podcast/a", "quran/s/102/18"), Kept(paper).all())
        repeat(40) { from.toggle("radio/${it + 100}") }
        assertEquals(24, Kept(paper).all().size)
        assertEquals("radio/139", Kept(paper).all().first())
        assertTrue("gone from the lists: it isn't shown", HomeShelf.of(library, places, Kept(Paper("podcast/nobody\nquran/s/0/500")), null).let { !it.chosen && it.atHand.size == 3 })
    }

    @Test fun `in all of the library, a station is found as a station and a reciter as a reciter`() {
        val stations = library.list("radio")!!.filter { it.plays } + library.list("radio")!!.filter { !it.plays }.flatMap { library.list(it.id)!! }
        assertEquals(178, stations.size)
        assertEquals(emptyList<String>(), stations.filter { library.search("إذاعة ${it.title}").first().id != it.id }.map { it.title })
        val reciters = library.list(QuranShelf.ALL)!!.flatMap { library.list(it.id)!! }
        assertEquals(248, reciters.size)
        assertEquals(emptyList<String>(), reciters.filter { r -> library.search(r.title).first { it.id.startsWith("quran/r/") || it.id.startsWith("radio/") }.id != r.id }.map { it.title })
    }

    @Test fun `a small tile says the name without what its picture says`() {
        fun short(title: String) = HomeItem("x", Section.PODCAST, title, null, null).short
        assertEquals("أسمار", short("بودكاست أسمار"))
        assertEquals("المعلقات السبع", short("المعلقات السبع (ضبط وحفظ)"))
        assertEquals("قول على قول", short("قول على قول"))
        assertEquals("nothing would be left of it", "(أ)", short("(أ)"))
        for (show in library.list("podcast")!! + library.list("adab")!!) assertTrue(show.title, short(show.title).isNotBlank())
    }
}
