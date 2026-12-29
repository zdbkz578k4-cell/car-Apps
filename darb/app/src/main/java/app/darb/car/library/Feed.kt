package app.darb.car.library

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.InputStream
import java.io.StringReader
import javax.xml.parsers.SAXParserFactory

/**
 * What a podcast's own feed (RSS) says: its episodes, the newest first, whatever their order in the
 * file. Read as it comes: feeds are often several megabytes, nearly all of it notes we don't show.
 */
class Feed(/** Its episodes tell one thing from its beginning. */ val serial: Boolean, val episodes: List<Episode>) {
    companion object {
        private const val MOST = 1_500

        fun read(input: InputStream): Feed {
            val factory = SAXParserFactory.newInstance()
            // A feed has no business with other files. Android's parser never opens them and doesn't know these names.
            runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
            val reader = Reader()
            try {
                factory.newSAXParser().parse(InputSource(input), reader)
            } catch (_: Enough) {
                // The rest is older than anyone will scroll to.
            }
            val dated = reader.episodes.withIndex().sortedWith(compareBy({ -it.value.publishedMs }, { it.index })).map { it.value }
            return Feed(reader.serial, dated.distinctBy { it.key })
        }
    }

    private class Enough : SAXException()

    private class Reader : DefaultHandler() {
        val episodes = ArrayList<Episode>()
        var serial = false
            private set

        private var inItem = false
        private var text: StringBuilder? = null
        private var title = ""
        private var url: String? = null
        private var published = 0L
        private var duration = 0L

        override fun resolveEntity(publicId: String?, systemId: String?) = InputSource(StringReader(""))

        override fun startElement(uri: String?, localName: String?, qName: String, attributes: Attributes) {
            text = null
            when (qName) {
                "item" -> { inItem = true; title = ""; url = null; published = 0; duration = 0 }
                "title", "pubDate", "itunes:duration", "itunes:type" -> text = StringBuilder()
                "enclosure" -> if (inItem && url == null) url = attributes.getValue("url")
                    ?.takeIf { (it.startsWith("https://") || it.startsWith("http://")) && attributes.getValue("type")?.startsWith("video") != true }?.trim()
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            text?.let { if (it.length < 500) it.append(ch, start, length) }
        }

        override fun endElement(uri: String?, localName: String?, qName: String) {
            val said = text?.toString()?.trim()
            text = null
            when (qName) {
                "title" -> if (inItem && title.isEmpty()) title = said.orEmpty().replace(Regex("\\s+"), " ")
                "pubDate" -> if (inItem) published = FeedDates.date(said.orEmpty())
                "itunes:duration" -> if (inItem) duration = FeedDates.duration(said.orEmpty())
                "itunes:type" -> if (!inItem) serial = said.equals("serial", ignoreCase = true)
                "item" -> {
                    inItem = false
                    url?.let { episodes += Episode(it, title, duration, published) }
                    if (episodes.size >= MOST) throw Enough()
                }
            }
        }
    }
}

/** The dates and lengths of feeds, which are written in more ways than their rules allow. */
internal object FeedDates {
    private val DATE = Regex("(\\d{1,2})\\s+([A-Za-z]{3})[a-z]*\\.?\\s+(\\d{4}|\\d{2})(?:\\s+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?\\s*([A-Za-z]{1,5}|[+-]\\d{2}:?\\d{2})?")
    private const val MONTHS = "janfebmaraprmayjunjulaugsepoctnovdec"
    private val ZONES = mapOf("EST" to -5, "EDT" to -4, "CST" to -6, "CDT" to -5, "MST" to -7, "MDT" to -6, "PST" to -8, "PDT" to -7)

    /** «Tue, 10 Dec 2024 05:00:00 +0300» in milliseconds since 1970, or 0. */
    fun date(text: String): Long {
        val (day, month, year, hour, minute, second, zone) = DATE.find(text)?.destructured ?: return 0
        val m = MONTHS.indexOf(month.lowercase()).takeIf { it >= 0 && it % 3 == 0 }?.let { it / 3 + 1 } ?: return 0
        val y = year.toInt().let { if (it < 100) 2000 + it else it }
        val offset = when {
            zone.startsWith("+") || zone.startsWith("-") -> zone.filter(Char::isDigit).let { (it.take(2).toInt() * 60 + it.drop(2).toInt()) * if (zone[0] == '-') -1 else 1 }
            else -> (ZONES[zone.uppercase()] ?: 0) * 60
        }
        fun n(s: String) = s.toIntOrNull() ?: 0
        val minutes = days(y, m, day.toInt()) * 24 * 60 + n(hour) * 60 + n(minute) - offset
        return (minutes * 60 + n(second)) * 1000
    }

    /** Days from 1970-01-01 to a day of the Gregorian calendar. */
    private fun days(year: Int, month: Int, day: Int): Long {
        val y = if (month <= 2) year - 1L else year.toLong()
        val era = y / 400
        val yearOfEra = y - era * 400
        val dayOfYear = (153 * (month + (if (month > 2) -3 else 9)) + 2) / 5 + day - 1
        return era * 146_097 + yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear - 719_468
    }

    /** «1:02:03», «62:03» or «3723», in milliseconds; 0 if it's none of these. */
    fun duration(text: String): Long {
        val parts = text.split(':').map { it.trim().substringBefore('.').toLongOrNull() ?: return 0 }
        if (parts.size > 3) return 0
        return parts.fold(0L) { sum, part -> sum * 60 + part } * 1000
    }
}
