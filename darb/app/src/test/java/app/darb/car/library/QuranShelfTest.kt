package app.darb.car.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Quran's tab, with the lists the app carries. */
class QuranShelfTest {
    private val quran = Quran.parse(File("src/main/assets/darb/reciters.json").readText(), File("src/main/assets/darb/suwar.json").readText())!!
    private val places = Places()
    private var friday = false
    private val shelf = QuranShelf(quran, places, ArabicTexts) { friday }
    private fun find(text: String) = Library(listOf(shelf), ArabicTexts).search(text)
    private val hour = 3_600_000L

    @Test fun theListsAreWhole() {
        assertEquals(114, quran.surahs.size)
        assertEquals("الكهف", quran.surah(18)!!.name)
        assertEquals("الدخان", quran.surah(44)!!.name)
        assertTrue(quran.reciters.size > 200)
        assertEquals("ids name one recitation each", quran.reciters.sumOf { it.recitations.size }, quran.reciters.flatMap { it.recitations }.distinctBy { it.id }.size)
        for (reciter in quran.reciters) for (recitation in reciter.recitations) {
            assertTrue(reciter.name, recitation.url(1).matches(Regex("https://cdn\\.mp3quran\\.net/audio/[\\w.\\-/]+/001\\.mp3")))
            assertTrue(recitation.name, recitation.name.isNotBlank() && !recitation.name.contains("-") && !recitation.name.contains("  "))
        }
    }

    @Test fun theTabStartsWithTheBestKnownReciters() {
        val first = shelf.list("quran")!!
        assertEquals(listOf("من أئمة الحرمين", "قرّاء معروفون", "أعلام التلاوة", "الجميع"), first.map { it.heading }.distinct())
        assertEquals("every one of them is on the site's list", QuranShelf.FEATURED.sumOf { it.second.size } + 1, first.size)
        assertEquals("عبدالرحمن السديس", first[0].title)
        assertEquals(Art.Plate(Section.QURAN, "س"), first[0].art)
        assertNull("the usual recitation needs no telling", first[0].subtitle)
        assertTrue(first.all { !it.plays && it.id.startsWith("quran/") })
    }

    @Test fun eachListOpensDownToItsSurahs() {
        for (entry in shelf.list("quran")!!.filter { it.id != QuranShelf.ALL }) {
            val list = shelf.list(entry.id)!!
            val surahs = if (list[0].plays) list else shelf.list(list[0].id)!!
            assertTrue(entry.title, surahs.all { it.plays })
        }
        val letters = shelf.list(QuranShelf.ALL)!!
        assertEquals("أ", letters.first().title)
        assertEquals("ي", letters.last().title)
        assertEquals("each reciter is under one letter", quran.reciters.size, letters.sumOf { shelf.list(it.id)!!.size })
        assertNull(shelf.list("quran/l/x"))
        assertNull(shelf.list("quran/r/999999"))
        assertNull(shelf.list("quran/m/word"))
    }

    @Test fun aReciterWithOneRecitationOpensOnItsSurahs() {
        val surahs = shelf.list("quran/r/54")!!
        assertEquals(114, surahs.size)
        val kahf = surahs[17]
        assertEquals("الكهف", kahf.title)
        assertEquals("مكية · 12 صفحة", kahf.subtitle)
        assertEquals(Art.Plate(Section.QURAN, "18"), kahf.art)
        assertEquals("مدنية · 48 صفحة", surahs[1].subtitle)
        assertEquals("مكية · صفحة واحدة", surahs[0].subtitle)
    }

    @Test fun aReciterWithSeveralShowsThemTheUsualOneFirst() {
        val husary = shelf.list("quran/r/118")!!
        assertEquals("حفص عن عاصم، مرتل", husary[0].title)
        assertEquals("114 سورة", husary[0].subtitle)
        assertEquals(6, husary.size)
        assertEquals("6 تلاوات", shelf.list("quran")!!.first { it.id == "quran/r/118" }.subtitle)
    }

    @Test fun choosingASurahPlaysTheRecitationFromIt() {
        val id = shelf.list("quran/r/102")!![0].id.let { shelf.list(it)!![17].id }
        val queue = shelf.queue(id)!!
        assertEquals(114, queue.tracks.size)
        assertEquals("سورة الكهف", queue.track.title)
        assertEquals("ماهر المعيقلي", queue.track.artist)
        assertEquals("سورة مريم", queue.tracks[queue.at + 1].title)
        assertTrue(queue.track.url.endsWith("/018.mp3"))
        assertEquals(id, queue.track.id)
        assertNull(shelf.queue("quran/s/102/115"))
        assertNull(shelf.queue("quran/s/102"))
        assertNull(shelf.queue("quran/r/102"))
    }

    @Test fun aLongSurahLeftUnfinishedIsFirst() {
        places.save("quran/s/54/2", hour, 2 * hour)
        places.save("quran/s/30/3", hour, 2 * hour)
        places.save("quran/s/54/4", hour, 2 * hour)
        val left = shelf.list("quran")!!.filter { it.heading == "أكمل الاستماع" }
        assertEquals("one for each recitation", listOf("سورة النساء" to "عبدالرحمن السديس", "سورة آل عمران" to "سعد الغامدي"), left.map { it.title to it.subtitle })
        assertEquals(0.5f, left[0].heard)
        assertEquals(0.5f, shelf.list("quran/r/54")!![1].heard)
    }

    @Test fun ofTheShortOnesOnlyTheLastIsThere() {
        places.save("quran/s/54/112", 20_000, 60_000)
        places.save("quran/s/30/113", 20_000, 60_000)
        assertEquals(listOf("سورة الفلق"), shelf.list("quran")!!.filter { it.heading == "أكمل الاستماع" }.map { it.title })
    }

    @Test fun onFridaysThereIsAlKahf() {
        friday = true
        places.save("quran/s/123/36", 60_000, hour)
        val list = shelf.list("quran")!!
        val kahf = list.single { it.heading == "ليوم الجمعة" }
        assertEquals("سورة الكهف", kahf.title)
        assertEquals("by the one heard last", "مشاري العفاسي", kahf.subtitle)
        // Begun already: it's under "continue".
        places.save(kahf.id, 10 * 60_000, hour)
        assertTrue(shelf.list("quran")!!.none { it.heading == "ليوم الجمعة" })
        assertEquals(kahf.id, shelf.list("quran")!![0].id)
    }

    @Test fun aSurahByAReciterIsFoundAsItsSaid() {
        for (said in listOf("شغّل سورة الكهف بصوت ماهر المعيقلي", "الكهف ماهر المعيقلي", "ماهر المعيقلي الكهف", "سوره الكهف للشيخ ماهر المعيقلي", "سورة 18 المعيقلي")) {
            val found = find(said).firstOrNull()
            assertNotNull(said, found)
            assertEquals(said, "سورة الكهف" to "ماهر المعيقلي", found!!.title to found.subtitle)
            assertTrue(found.plays)
        }
        assertEquals("سورة آل عمران" to "علي بن عبدالرحمن الحذيفي", find("آل عمران الحذيفي")[0].let { it.title to it.subtitle })
        assertEquals("سورة النبأ", find("جزء عم")[0].title)
        assertEquals("سورة الشرح", find("سورة الانشراح")[0].title)
        assertEquals("سورة يس" , find("يس")[0].title)
    }

    @Test fun aSurahAloneOffersTheKnownRecitersTheOnesHeardFirst() {
        places.save("quran/s/112/1", 1_000, 60_000)
        val found = find("البقرة")
        assertEquals("محمد صديق المنشاوي", found[0].subtitle)
        assertEquals(6, found.size)
        assertEquals("one line for each", 6, found.map { it.subtitle }.distinct().size)
        assertTrue(found.all { it.title == "سورة البقرة" && it.plays })
    }

    @Test fun aReciterIsFoundByWhatIsTyped() {
        assertEquals("محمد أيوب", find("محمد أيوب")[0].title)
        assertEquals("عبدالباسط عبدالصمد", find("عبد الباسط")[0].title)
        assertEquals("سعد الغامدي", find("الغامدي")[0].title)
        assertEquals("إبراهيم الأخضر", find("ابراهيم الاخضر")[0].title)
        assertTrue("both the surah and the men called so", find("يوسف").map { it.heading }.distinct() == listOf("سور", "قرّاء"))
        assertEquals("only the surah when it's named so", listOf("سور"), find("سورة يوسف").map { it.heading }.distinct())
        assertEquals("سورة الكهف", find("كه")[0].title)
        assertEquals(emptyList<Entry>(), find("زقزوق"))
    }

    @Test fun playTheQuranGoesOnFromWhereItWasLeft() {
        assertEquals("سورة الفاتحة", find("شغل القرآن الكريم")[0].title)
        places.save("quran/s/54/2", hour, 2 * hour)
        assertEquals("سورة البقرة" to "عبدالرحمن السديس", find("شغّل القرآن")[0].let { it.title to it.subtitle })
        assertEquals(emptyList<Entry>(), find(""))
    }

    @Test fun anAnswerThatIsNotWholeIsRefused() {
        val suwar = File("src/main/assets/darb/suwar.json").readText()
        assertNull(Quran.parse("""{"reciters":[]}""", suwar))
        assertNull(Quran.parse(File("src/main/assets/darb/reciters.json").readText(), suwar.replace("\"id\":114", "\"id\":115")))
        assertTrue(runCatching { Quran.parse("<html>", suwar) }.isFailure)
    }
}
