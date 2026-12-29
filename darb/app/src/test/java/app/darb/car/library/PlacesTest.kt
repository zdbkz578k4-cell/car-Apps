package app.darb.car.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlacesTest {
    private val minute = 60_000L

    private class Paper : Places.Store {
        var text: String? = null
        override fun read() = text
        override fun write(text: String) { this.text = text }
    }

    @Test fun anEpisodeGoesOnFromJustBeforeWhereItWasLeft() {
        val places = Places()
        places.save("podcast/a/1", 20 * minute, 60 * minute)
        assertEquals(20 * minute - 3_000, places.start("podcast/a/1"))
        assertEquals(1 / 3f, places.heard("podcast/a/1")!!, 0.001f)
        assertEquals(0, places.start("podcast/a/2"))
        assertNull(places.heard("podcast/a/2"))
    }

    @Test fun aFewSecondsAreNotAPlace() {
        val places = Places()
        places.save("podcast/a/1", 9_000, 60 * minute)
        assertEquals(0, places.start("podcast/a/1"))
        assertNull(places.heard("podcast/a/1"))
    }

    @Test fun whatWasHeardToItsEndStartsOver() {
        val places = Places()
        places.save("podcast/a/1", 60 * minute - 20_000, 60 * minute)
        assertEquals(1f, places.heard("podcast/a/1"))
        assertEquals(0, places.start("podcast/a/1"))
        assertEquals("it isn't left unfinished", emptyList<String>(), places.recent("podcast/"))
        places.finish("podcast/a/2", 5 * minute)
        assertEquals(1f, places.heard("podcast/a/2"))
        // Half a minute before the end of a two-minute one isn't its end.
        places.save("podcast/a/3", 95_000, 120_000)
        assertEquals(0.79f, places.heard("podcast/a/3")!!, 0.01f)
    }

    @Test fun aLongSurahGoesOnAndAShortOneStartsOver() {
        val places = Places()
        places.save("quran/s/102/2", 50 * minute, 120 * minute)
        places.save("quran/s/102/36", 5 * minute, 9 * minute)
        assertEquals(50 * minute - 3_000, places.start("quran/s/102/2"))
        assertEquals(0, places.start("quran/s/102/36"))
    }

    @Test fun aBroadcastHasNoPlace() {
        val places = Places()
        places.save("radio/108", 50 * minute, 0)
        assertEquals(0, places.start("radio/108"))
        assertNull(places.heard("radio/108"))
        assertEquals(listOf("radio/108"), places.recent("radio/"))
    }

    @Test fun theLatestIsFirst() {
        val places = Places()
        for (id in listOf("podcast/a/1", "podcast/b/1", "radio/1", "podcast/a/2", "podcast/b/1")) places.save(id, minute, 60 * minute)
        assertEquals(listOf("podcast/b/1", "podcast/a/2", "podcast/a/1"), places.recent("podcast/"))
        places.finish("podcast/a/1", 60 * minute)
        assertEquals("podcast/a/1", places.last())
        assertEquals(listOf("podcast/b/1", "podcast/a/2"), places.recent("podcast/"))
    }

    @Test fun placesOutliveTheApp() {
        val paper = Paper()
        val places = Places(paper) { 77 }
        places.save("podcast/a/1", 20 * minute, 60 * minute)
        places.finish("podcast/a/2", 30 * minute)
        val later = Places(paper)
        assertEquals(places.of("podcast/a/1"), later.of("podcast/a/1"))
        assertEquals(Places.Place(30 * minute, 30 * minute, 77, true), later.of("podcast/a/2"))
        assertEquals("podcast/a/2", later.last())
        // A damaged file loses its damaged lines, no more.
        paper.text = "podcast/a/1\t5\n\u0000\u0001\npodcast/a/9\tx\t1\n" + paper.text
        assertEquals(places.of("podcast/a/2"), Places(paper).of("podcast/a/2"))
    }

    @Test fun theOldestAreForgotten() {
        val paper = Paper()
        val places = Places(paper)
        repeat(1_000) { places.save("podcast/a/$it", minute, 60 * minute) }
        assertNull(places.of("podcast/a/500"))
        assertEquals(400, paper.text!!.lines().size)
    }
}
