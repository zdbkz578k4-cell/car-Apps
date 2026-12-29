package app.darb.car.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime

/** Podcasts' own feeds, as they're really written. */
class FeedTest {
    private fun ms(iso: String) = OffsetDateTime.parse(iso).toInstant().toEpochMilli()

    private fun feed(channel: String = "", vararg items: String) = """<?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd" xmlns:content="http://purl.org/rss/1.0/modules/content/">
        <channel><title>بودكاست</title><pubDate>Mon, 01 Jan 2024 00:00:00 GMT</pubDate>$channel ${items.joinToString("")}</channel></rss>""".byteInputStream()

    private fun item(n: Int, date: String, more: String = "") = """<item><title><![CDATA[الحلقة $n: قال & قيل]]></title>
        <description>&lt;p&gt;طويل&lt;/p&gt;</description><content:encoded><![CDATA[<title>no</title>]]></content:encoded>
        <enclosure url="https://a.example/$n/audio.mp3?x=1&amp;y=2" length="1" type="audio/mpeg"/>
        <pubDate>$date</pubDate><itunes:duration>01:02:03</itunes:duration>$more</item>"""

    @Test fun theNewestIsFirstWhateverTheOrderInTheFile() {
        val feed = Feed.read(feed("", item(1, "Tue, 02 Jan 2024 08:00:00 +0300"), item(3, "Thu, 04 Jan 2024 05:00:00 GMT"), item(2, "Wed, 03 Jan 2024 05:00:00 GMT")))
        assertFalse(feed.serial)
        assertEquals(listOf("الحلقة 3: قال & قيل", "الحلقة 2: قال & قيل", "الحلقة 1: قال & قيل"), feed.episodes.map { it.title })
        val oldest = feed.episodes.last()
        assertEquals("https://a.example/1/audio.mp3?x=1&y=2", oldest.url)
        assertEquals(3_723_000, oldest.durationMs)
        assertEquals(ms("2024-01-02T05:00:00Z"), oldest.publishedMs)
    }

    @Test fun aSerialSaysSo() {
        assertTrue(Feed.read(feed("<itunes:type>serial</itunes:type>", item(1, ""))).serial)
        assertFalse(Feed.read(feed("<itunes:type>episodic</itunes:type>", item(1, "", "<itunes:type>serial</itunes:type>"))).serial)
    }

    @Test fun whatHasNoSoundIsLeftOut() {
        val feed = Feed.read(feed("", "<item><title>كتابة</title></item>",
            """<item><title>صورة</title><enclosure url="https://a.example/v.mp4" type="video/mp4"/></item>""",
            """<item><title>ملف</title><enclosure url="file:///etc/passwd" type="audio/mpeg"/></item>""", item(1, "")))
        assertEquals(1, feed.episodes.size)
        assertEquals(0, feed.episodes[0].publishedMs)
    }

    @Test fun aFeedOpensNoOtherFile() {
        val trap = """<?xml version="1.0"?><!DOCTYPE rss [<!ENTITY x SYSTEM "file:///etc/hostname">]>
            <rss><channel><item><title>أ&x;ب</title><enclosure url="https://a.example/1.mp3" type="audio/mpeg"/></item></channel></rss>"""
        assertEquals("أب", Feed.read(trap.byteInputStream()).episodes.single().title)
    }

    @Test fun datesInTheirManyWays() {
        assertEquals(ms("2024-12-10T05:00:00Z"), FeedDates.date("Tue, 10 Dec 2024 05:00:00 GMT"))
        assertEquals(ms("2024-12-10T05:00:00+03:00"), FeedDates.date("Tue, 10 Dec 2024 05:00:00 +0300"))
        assertEquals(ms("2024-12-10T05:00:00-05:00"), FeedDates.date("10 December 2024 05:00 EST"))
        assertEquals(ms("2019-02-28T23:59:59-08:00"), FeedDates.date("Thu, 28 Feb 2019 23:59:59 PST"))
        assertEquals(ms("2024-02-29T00:00:00Z"), FeedDates.date("Thu, 29 Feb 24"))
        assertEquals(0, FeedDates.date("yesterday"))
        for (month in 1..12) for (year in listOf(1999, 2000, 2023, 2024, 2100)) {
            val name = "JanFebMarAprMayJunJulAugSepOctNovDec".substring(3 * month - 3, 3 * month)
            assertEquals(ms("%d-%02d-28T12:30:15Z".format(year, month)), FeedDates.date("28 $name $year 12:30:15 +0000"))
        }
    }

    @Test fun lengthsInTheirThreeWays() {
        assertEquals(3_723_000, FeedDates.duration("1:02:03"))
        assertEquals(3_723_000, FeedDates.duration("62:03"))
        assertEquals(3_723_000, FeedDates.duration("3723"))
        assertEquals(3_723_000, FeedDates.duration(" 3723.45 "))
        assertEquals(0, FeedDates.duration("an hour"))
        assertEquals(0, FeedDates.duration(""))
    }
}
