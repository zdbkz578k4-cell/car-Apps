package app.darb.car.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The podcasts' tab and the literature's, with the Adab app's own catalogue. */
class ShowsShelfTest {
    private val shows = Show.parse(File("../../adab/app/src/main/assets/catalog.json").readText())
    private val places = Places()
    private val podcasts = ShowsShelf(Section.PODCAST, shows, places, ArabicTexts)
    private val adab = ShowsShelf(Section.ADAB, shows, places, ArabicTexts)
    private fun find(text: String) = Library(listOf(podcasts, adab), ArabicTexts).search(text)
    private fun show(id: String) = shows.single { it.id == id }
    private fun titles(shelf: ShowsShelf, show: String) = shelf.list("${shelf.section.id}/$show")!!.map { it.title }

    @Test fun nothingOfTheCatalogueIsLeftOut() {
        assertEquals(33, shows.size)
        assertEquals(2_349, shows.sumOf { it.episodes.size })
        assertEquals(14, podcasts.list("podcast")!!.size)
        assertEquals(19, adab.list("adab")!!.size)
        assertEquals("each part has a name of its own", 2_349, shows.flatMap { s -> s.episodes.map { s.id + it.key } }.distinct().size)
        assertTrue(podcasts.list("podcast")!!.all { it.art is Art.Web && it.heading == "البرامج" })
    }

    @Test fun literatureComesBeforeHistory() {
        val headings = adab.list("adab")!!.map { it.heading }
        assertEquals(listOf("الأدب", "التاريخ"), headings.distinct())
        assertEquals(headings.sortedBy { it != "الأدب" }, headings)
    }

    @Test fun podcastsStartWithTheirNewestAndBooksWithTheirFirst() {
        assertEquals("الحلقة (239) كيف نجوا من الحجاج ؟", titles(podcasts, "podcast_isaloo_altarikh").first())
        assertEquals("المقدمة", titles(adab, "podcast_maqamat_hariri").first())
        assertEquals("01 - مقدمة صاحب النسخة", titles(adab, "kalila_wa_dimna").first())
        assertEquals("الليلة الأولى", titles(podcasts, "podcast_1001_sowt").first())
    }

    @Test fun titlesLeaveOutWhatTheScreenSaysAlready() {
        assertEquals("العيون في الشعر العربي", Show.clean("العيون في الشعر العربي | بودكاست مع الصاهود", "بودكاست مع الصاهود", "الإذاعة والتلفاز"))
        assertEquals("بهاء الدين زهير: الجزء الأول", Show.clean("ترانيم عربيّة مع عارف حجّاوي | بهاء الدين زهير: الجزء الأول", "ترانيم عربية (عارف حجّاوي)", "تنوين بودكاست • عارف حجّاوي"))
        assertEquals("إيمانيويل كانط", Show.clean("إيمانيويل كانط - بصوت:  نزار طه حاج أحمد", "بودكاست لسان عربي", "نزار طه حاج أحمد"))
        assertEquals("معلقة طَرَفة بن العبد", Show.clean("معلقة طَرَفة بن العبد", "المعلقات السبع (ضبط وحفظ)", "د. فيصل المنصور"))
        assertEquals("كليلة ودمنة — باب مقدمة الكتاب".replace(" — ", " - "), Show.clean("كليلة ودمنة — باب مقدمة الكتاب", "بودكاست رِواق", "رواق للتراث والكتب"))
        assertEquals("a word joined by a dash stays whole", "وجهًا-لوجه", Show.clean("وجهًا-لوجه", "س", "ص"))
        assertNull(Show.clean("001 - تاريخ الأندلس المفقود", "تاريخ الأندلس المفقود", "د. طارق السويدان"))
        assertEquals("الحلقة 1", titles(adab, "hist_andalus_suwaidan").first())
        assertEquals("الحلقة 22", titles(adab, "sharh_muallaqat_shanqiti").last())
        assertEquals("قول على قول", show("qawl_ala_qawl").title)
        assertTrue("no part is without a title", shows.all { s -> titles(if (s.section == Section.PODCAST) podcasts else adab, s.id).all { it.isNotBlank() } })
    }

    @Test fun everyShowIsFoundByItsNameAndAPartByItsNumber() {
        assertEquals(emptyList<String>(), shows.filter { find(it.title).firstOrNull()?.id != "${it.section.id}/${it.id}" }.map { it.title })
        for (number in listOf(1, 2, 10, 19)) assertTrue("$number", find("دانشمند $number")[0].title.startsWith("دانشمند ($number)"))
    }

    @Test fun choosingAPartPlaysOnFromIt() {
        val list = podcasts.list("podcast/podcast_lisan_arabi")!!
        val queue = podcasts.queue(list[300].id)!!
        assertEquals(20, queue.at)
        assertEquals(121, queue.tracks.size)
        assertEquals(list[300].title, queue.track.title)
        assertEquals("بودكاست لسان عربي", queue.track.artist)
        assertEquals("نزار طه حاج أحمد", queue.track.album)
        assertEquals(list[301].id, queue.tracks[21].id)
        assertEquals(0, podcasts.queue(list[0].id)!!.at)
        assertEquals("the last one has nothing after it", 20, podcasts.queue(list.last().id)!!.tracks.lastIndex)
        assertNull(podcasts.queue("podcast/podcast_lisan_arabi/000000000000"))
        assertNull(podcasts.queue("podcast/none/000000000000"))
        assertNull("not this tab's", adab.queue(list[0].id))
    }

    @Test fun whatWasLeftUnfinishedIsFirst() {
        val a = podcasts.list("podcast/podcast_asmar")!!
        val b = podcasts.list("podcast/podcast_atlal")!!
        places.save(a[3].id, 60_000, 600_000)
        places.save(b[1].id, 300_000, 600_000)
        places.save(a[5].id, 300_000, 600_000)
        val first = podcasts.list("podcast")!!
        assertEquals(listOf(a[5].title, b[1].title), first.takeWhile { it.heading == "أكمل الاستماع" }.map { it.title })
        assertEquals("بودكاست أسمار", first[0].subtitle)
        assertEquals(0.5f, first[0].heard)
    }

    @Test fun aRecordingIsTheSameWhateverItsPublisherPutsAroundItsAddress() {
        val plain = Episode.key("https://injector.simplecastaudio.com/feded00c/episodes/c5d8ee2e/audio/128/default.mp3?aid=rss_feed")
        assertEquals(plain, Episode.key("https://injector.simplecastaudio.com/feded00c/episodes/c5d8ee2e/audio/128/default.mp3?aid=other&t=1"))
        val counted = Episode.key("https://pscrb.fm/rss/p/p.podderapp.com/5624967720/injector.simplecastaudio.com/feded00c/episodes/c5d8ee2e/audio/128/default.mp3?a=b")
        assertEquals(counted, Episode.key("https://dts.podtrac.com/redirect.mp3/injector.simplecastaudio.com/feded00c/episodes/c5d8ee2e/audio/128/default.mp3"))
        assertNotEquals(Episode.key("https://a.example/1/audio.mp3"), Episode.key("https://a.example/2/audio.mp3"))
        assertNotEquals("a script's address is all it has", Episode.key("https://a.example/play?id=1"), Episode.key("https://a.example/play?id=2"))
        assertEquals(12, plain.length)
    }

    @Test fun aSearchFindsShowsAndTheirParts() {
        assertEquals("بودكاست أسمار", find("بودكاست أسمار")[0].title)
        assertEquals("كليلة ودمنة (الكتاب المسموع الكامل)", find("كليلة ودمنة").first { !it.plays }.title)
        val jahiz = find("الجاحظ")
        assertEquals("the book by him before what's told of him", "البخلاء للجاحظ (الكتاب المسموع)", jahiz[0].title)
        assertTrue(jahiz.any { it.title.contains("مع الجاحظ") && it.plays && it.subtitle == "بودكاست أطلال" })
        assertEquals(emptyList<Entry>(), find("زقزوق"))
        assertTrue(find("الحلقة").size <= 80)
    }

    @Test fun playPodcastGoesOnWithTheOneLeftUnfinished() {
        val part = podcasts.list("podcast/podcast_atlal")!![1]
        places.save(part.id, 300_000, 600_000)
        assertEquals(part.id, find("شغّل بودكاست")[0].id)
    }

    @Test fun aShowPlaysFromItsFirstPartThatWasNotHeard() {
        val library = Library(listOf(podcasts, adab), ArabicTexts)
        val show = podcasts.list("podcast")!!.first { it.id == "podcast/podcast_atlal" }
        val parts = podcasts.list(show.id)!!
        assertEquals(parts[0].id, library.plays(show))
        places.finish(parts[0].id, 600_000)
        assertEquals(parts[1].id, library.plays(show))
    }
}
