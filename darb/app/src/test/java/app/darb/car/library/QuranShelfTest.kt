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

    /** As the 604 pages of the Madinah mushaf have them, by three tables besides the site's (quran-meta, quran-db, @kmaslesa/quran-metadata). */
    @Test fun aSurahHasThePagesOfTheMushaf() {
        val pages = mapOf(1 to 1, 2 to 48, 3 to 27, 18 to 12, 36 to 6, 55 to 4, 67 to 3, 78 to 2, 79 to 2, 80 to 1, 81 to 1, 84 to 1, 88 to 1, 90 to 1, 94 to 1, 96 to 1, 98 to 2, 114 to 1)
        assertEquals(pages, pages.keys.associateWith { quran.surah(it)!!.pages })
        assertEquals(listOf("الانفطار", "الانشقاق", "سبأ", "النبأ"), listOf(82, 84, 34, 78).map { quran.surah(it)!!.name })
    }

    /** All 30,337 of them: the right address, name and neighbours. */
    @Test fun everyRecordingIsTheSurahItSays() {
        var recordings = 0
        for (reciter in quran.reciters) for (recitation in reciter.recitations) recitation.surahs.forEachIndexed { i, number ->
            val queue = shelf.queue(QuranShelf.id(recitation, number))!!
            assertEquals("سورة ${quran.surah(number)!!.name}", queue.track.title)
            assertTrue(queue.track.url, queue.track.url.endsWith("/%03d.mp3".format(number)))
            assertEquals(recitation.surahs.getOrNull(i + 1)?.let(recitation::url), queue.tracks.getOrNull(queue.at + 1)?.url)
            assertEquals(recitation.surahs.getOrNull(i - 1)?.let(recitation::url), queue.tracks.getOrNull(queue.at - 1)?.url)
            recordings++
        }
        assertEquals(30_337, recordings)
    }

    @Test fun everySurahIsFoundByItsName() {
        for (surah in quran.surahs) for (said in listOf(surah.name, "سورة ${surah.name}", "سورة ${surah.number}", "شغّل سورة ${surah.name} بصوت سعد الغامدي")) {
            val found = find(said).firstOrNull()
            assertEquals(said, "سورة ${surah.name}", found?.title)
            if ("الغامدي" in said) assertEquals("سعد الغامدي", found!!.subtitle)
        }
    }

    @Test fun everyReciterIsFoundByHisName() {
        assertEquals(emptyList<String>(), quran.reciters.filter { r -> find(r.name).firstOrNull { it.id.startsWith("quran/r/") }?.id != "quran/r/${r.id}" }.map { it.name })
    }

    /** What people call them besides, and by the words they begin with. */
    @Test fun aSurahIsFoundByItsOtherNames() {
        val names = mapOf("الانشقاق" to 84, "الإنشقاق" to 84, "الانفطار" to 82, "سبإ" to 34, "النبإ" to 78, "الزلزال" to 99, "القتال" to 47, "الملائكة" to 35, "المؤمن" to 40, "حم السجدة" to 41,
            "سبحان" to 17, "بني إسرائيل" to 17, "الاسراء" to 17, "براءة" to 9, "الدهر" to 76, "هل أتى" to 76, "الانشراح" to 94, "ألم نشرح" to 94, "اقرأ" to 96, "القيمة" to 98, "لم يكن" to 98, "التكاثر" to 102,
            "ألهاكم" to 102, "اللهب" to 111, "المسد" to 111, "تبت" to 111, "أبي لهب" to 111, "تبت يدا أبي لهب" to 111, "الصمد" to 112, "قل هو الله أحد" to 112, "ن" to 68, "نون" to 68, "القلم" to 68, "ص" to 38, "ق" to 50,
            "يس" to 36, "ياسين" to 36, "طه" to 20, "تبارك" to 67, "عم" to 78, "عم يتساءلون" to 78, "سأل سائل" to 70, "الم السجدة" to 32, "السجدة" to 32, "لإيلاف قريش" to 106, "أرأيت" to 107, "إذا جاء نصر الله" to 110,
            "إذا جاء نصر الله والفتح" to 110, "قد سمع" to 58, "الشريعة" to 45, "التطفيف" to 83, "إذا زلزلت" to 99, "إذا زلزلت الأرض" to 99, "إنا فتحنا" to 48, "النساء القصرى" to 65, "والعصر" to 103, "والضحى" to 93, "والشمس" to 91, "والليل" to 92,
            "والتين" to 95, "والفجر" to 89, "والنجم" to 53, "والطور" to 52, "والمرسلات" to 77, "والنازعات" to 79, "والعاديات" to 100, "والسماء والطارق" to 86, "عبس وتولى" to 80, "قل يا أيها الكافرون" to 109, "إنا أعطيناك الكوثر" to 108,
            "أم الكتاب" to 1, "الحمد" to 1, "إنا أنزلناه" to 97, "إنا أنزلناه في ليلة القدر" to 97, "هل أتاك" to 88, "سبح اسم ربك الأعلى" to 87, "قل أوحي" to 72, "قل أعوذ برب الناس" to 114, "المعوذتين" to 113, "ال عمران" to 3, "آل عمران" to 3)
        val found = names.mapValues { (name, _) -> find("سورة $name").firstOrNull()?.id?.substringAfterLast('/')?.toInt() }
        assertEquals(emptyMap<String, Int?>(), found.filter { (name, surah) -> surah != names[name] })
        assertEquals("a surah that was named is better said by another than not at all", "سورة الكهف", find("سورة الكهف بصوت فلان الفلاني")[0].title)
        assertEquals("a common word is no surah on its own", emptyList<Entry>(), find("الشريعة"))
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
