package app.darb.car.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RadioShelfTest {
    private val stations = Station.parse(File("src/main/assets/darb/radios.json").readText())!!
    private val places = Places()
    private val shelf = RadioShelf(stations, places, ArabicTexts)
    private fun find(text: String) = Library(listOf(shelf), ArabicTexts).search(text)

    @Test fun everyStationIsInOneListUnderANameOfItsOwn() {
        assertEquals(178, stations.size)
        assertEquals("إذاعة القرآن الكريم - السعودية", stations[0].name)
        val twice = stations.groupBy { it.name }.filter { it.value.size > 1 }.keys
        assertEquals("names that can't be told apart", emptySet<String>(), twice)
        for (s in stations) {
            assertTrue("«${s.name}»", s.name == s.name.trim(' ', '-', '*') && "  " !in s.name && " -" !in s.name.replace(" - ", ""))
        }
    }

    @Test fun theTabHasTheGeneralStationsAndOpensTheLongLists() {
        val first = shelf.list("radio")!!
        assertEquals(listOf("إذاعات القرآن", "علوم وسيرة", "مزيد من الإذاعات"), first.map { it.heading }.distinct())
        assertEquals(11, first.count { it.heading == "إذاعات القرآن" })
        val (reciters, translations) = first.filter { !it.plays }
        assertEquals("إذاعات القرّاء", reciters.title)
        val all = first.count { it.plays } + shelf.list(reciters.id)!!.size + shelf.list(translations.id)!!.size
        assertEquals(stations.size, all)
        assertTrue(shelf.list(translations.id)!!.any { it.title == "الألمانية" })
        assertTrue(shelf.list(translations.id)!!.none { it.title.startsWith("ترجمة معاني") })
        assertNull(shelf.list("radio/g/none"))
    }

    @Test fun theOnesHeardLastAreFirstAndNextIsTheNextOfItsKind() {
        places.save("radio/109", 60_000, 0)
        places.save("radio/108", 60_000, 0)
        assertEquals(listOf("radio/108", "radio/109"), shelf.list("radio")!!.filter { it.heading == "آخر ما سمعت" }.map { it.id })
        val queue = shelf.queue("radio/108")!!
        assertTrue(queue.track.live)
        assertEquals("إذاعات القرآن", queue.track.artist)
        assertEquals("radio/109", queue.tracks[queue.at + 1].id)
        assertNull(shelf.queue("radio/5555555"))
    }

    @Test fun stationsAreFoundByNameOrWhenTheRadioIsAskedFor() {
        assertEquals("radio/109082", find("إذاعة القرآن الكريم")[0].id)
        assertEquals("سعد الغامدي", find("إذاعة سعد الغامدي")[0].title)
        places.save("radio/114", 60_000, 0)
        assertEquals("radio/114", find("شغّل الراديو")[0].id)
    }

    @Test fun aCountrysStationsAreTakenOnlyWhenTheyAreWhole() {
        val answer = """[
            {"stationuuid":"96062a7b-0601-11e8-ae97-52543be04c81","name":" MBC  FM ","url":"http://a.example/mbc","url_resolved":"https://a.example/mbc.aac","lastcheckok":1},
            {"stationuuid":"96062a7b-0601-11e8-ae97-52543be04c82","name":"MBC FM","url":"https://b.example/again","lastcheckok":1},
            {"stationuuid":"96062a7b-0601-11e8-ae97-52543be04c83","name":"صامتة","url":"https://b.example/2","lastcheckok":0},
            {"stationuuid":"../../x","name":"bad","url":"https://b.example/3"},
            {"stationuuid":"96062a7b-0601-11e8-ae97-52543be04c84","name":"bad","url":"file:///etc/passwd"},
            {"stationuuid":"96062a7b-0601-11e8-ae97-52543be04c85","name":"العربية","url":"https://b.example/4","url_resolved":""}
        ]"""
        val found = Station.parseCountry(answer)
        assertEquals(listOf("MBC FM" to "https://a.example/mbc.aac", "العربية" to "https://b.example/4"), found.map { it.name to it.url })
        val shelf = RadioShelf(stations + found, places, ArabicTexts, "السعودية")
        assertEquals(listOf("إذاعات القرآن", "إذاعات من السعودية", "علوم وسيرة", "مزيد من الإذاعات"), shelf.list("radio")!!.map { it.heading }.distinct())
        assertEquals(emptyList<Station>(), Station.parseCountry("[]"))
        assertNull(Station.parse("""{"radios":[]}"""))
    }
}
