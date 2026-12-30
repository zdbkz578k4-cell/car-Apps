package app.darb.car.library

import app.darb.car.library.signs.Photos
import net.prototux.aare.R
import org.json.JSONArray
import org.json.JSONObject

class Station(val id: String, val name: String, val url: String, val group: Group) {
    enum class Group { GENERAL, COUNTRY, LEARNING, RECITERS, TRANSLATIONS }

    val words: List<String> = Words.of(name)

    companion object {
        /** mp3quran.net's stations (api/v3/radios), or null if the answer isn't whole. */
        fun parse(radios: String): List<Station>? {
            val list = JSONObject(radios).getJSONArray("radios")
            val stations = (0 until list.length()).mapNotNull { i ->
                val r = list.getJSONObject(i)
                val id = r.getInt("id")
                val url = r.optString("url").takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: return@mapNotNull null
                val name = tidy(r.optString("name"))
                val slug = url.substringAfterLast('/').lowercase()
                val group = when {
                    id in GENERAL -> Group.GENERAL
                    id in LEARNING -> Group.LEARNING
                    "باللغة" in name || slug.startsWith("translation") -> Group.TRANSLATIONS
                    else -> Group.RECITERS
                }
                Station(id.toString(), when (group) {
                    Group.TRANSLATIONS -> language(name, slug)
                    Group.RECITERS -> reciter(name, slug)
                    else -> name.substringBefore(" - 400 ")
                }, url, group).takeIf { it.words.isNotEmpty() }
            }
            return if (stations.size < 20) null else stations.sortedBy { s -> GENERAL.indexOf(s.id.toInt()).let { if (it < 0) Int.MAX_VALUE else it } }
        }

        /** Stations of a country from Radio Browser's list (json/stations/...), the most listened to first; empty if there are none to trust. */
        fun parseCountry(stations: String): List<Station> {
            val list = JSONArray(stations)
            return (0 until list.length()).mapNotNull { i ->
                val s = list.optJSONObject(i) ?: return@mapNotNull null
                val id = s.optString("stationuuid").takeIf { UUID.matches(it) } ?: return@mapNotNull null
                val url = s.optString("url_resolved").ifEmpty { s.optString("url") }.takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: return@mapNotNull null
                val name = s.optString("name").replace(Regex("\\s+"), " ").trim().take(60)
                if (s.optInt("lastcheckok", 1) == 0) null else Station(GENERAL_ID + id, name, url, Group.COUNTRY).takeIf { it.words.isNotEmpty() }
            }.distinctBy { it.words }.take(MOST_OF_A_COUNTRY)
        }

        /** A station of the country's, which may play music, rather than one of mp3quran.net's. */
        fun isGeneral(mediaId: String?): Boolean = mediaId?.startsWith("${Section.RADIO.id}/$GENERAL_ID") == true

        private const val GENERAL_ID = "rb-"

        /** The stations everyone looks for, the first ones of the tab, in this order. */
        private val GENERAL = listOf(109082, 108, 109, 10902, 123, 115, 109060, 114, 10906, 10907, 110)
        private val LEARNING = setOf(113, 116, 10903, 10904, 21114, 21115, 21116, 21117, 109061, 109066, 109067, 109069, 109073, 109076, 109083)
        private const val MOST_OF_A_COUNTRY = 40
        private val UUID = Regex("[0-9a-fA-F-]{36}")

        /** The site's names end in dashes and stars, a mark of its own. */
        private fun tidy(name: String) = name.trim(' ', '-', '*', '\u00A0').replace(Regex("\\s+"), " ").replace("القران", "القرآن")
            .replace("تفسير القرآن الكريم-", "")

        /** «ترجمة معاني القرآن باللغة الأوردية» is «الأوردية» under its heading; two of the same language differ by who recites. */
        private fun language(name: String, slug: String): String {
            val language = name.substringAfter("باللغة ", name).trim()
            val more = TRANSLATION_BY.entries.firstOrNull { slug.endsWith(it.key) }?.value
            return if (more == null || " - " in language) language.replace(" -", "، ").replace("- ", "، ").trim('-', ' ').replace("  ", " ") else "${language.substringBefore(" -")}، $more"
        }

        private val TRANSLATION_BY = mapOf("walk_basit" to "ترجمة والك", "english_basit" to "مع عبدالباسط", "english_bsfr" to "مع بصفر",
            "sds_shur" to "مع السديس والشريم", "urdu_minsh" to "مع المنشاوي", "spanish_afs" to "مع العفاسي", "filipino" to "المختصر في التفسير")

        /** Two stations of one reciter have the same name on the site; the address says which recitation it is. */
        private fun reciter(name: String, slug: String): String {
            val bare = name.removePrefix("شيخ ").replace(Regex("^[أإا]ذاعة "), "")
            val recitation = RECITATIONS.entries.firstOrNull { slug.endsWith(it.key) }?.value ?: return bare.replace(" - ", "، ")
            return "$bare، $recitation"
        }

        private val RECITATIONS = mapOf("_mojawwad" to "المجوّد", "_warsh" to "ورش", "_qalon" to "قالون", "_khalaf" to "خلف عن حمزة", "_assosi" to "السوسي",
            "_albizi" to "البزي وقنبل", "_aldorai" to "الدوري عن الكسائي", "_aldori_an_abi_amr" to "الدوري عن أبي عمرو",
            "_ibn_thakwan_an_ibn_amr" to "ابن ذكوان", "_alasbahani" to "الأصبهاني عن ورش")
    }
}

/** The radio's tab: broadcasts, which have no beginning to go back to; [country] is the name of the one whose own stations are among them. */
class RadioShelf(private val stations: List<Station>, private val places: Places, private val texts: Texts, private val country: String = "") : Shelf {
    override val section = Section.RADIO

    override fun list(id: String): List<Entry>? = when {
        id == section.id -> first()
        id.startsWith(GROUP) -> Station.Group.entries.firstOrNull { it.name.equals(id.removePrefix(GROUP), ignoreCase = true) }
            ?.let { group -> of(group).map { entry(it) } }?.ifEmpty { null }
        else -> null
    }

    private fun first(): List<Entry> = buildList {
        val last = places.recent(PREFIX).mapNotNull(::station).take(RECENT)
        last.mapTo(this) { entry(it, texts.text(R.string.darb_lib_heard)) }
        for (group in listOf(Station.Group.GENERAL, Station.Group.COUNTRY, Station.Group.LEARNING)) of(group).mapTo(this) { entry(it, heading(group)) }
        addAll(folders())
    }

    /** The long lists, each opened by a row of its own. */
    private fun folders(): List<Entry> = listOf(Station.Group.RECITERS, Station.Group.TRANSLATIONS).filter { of(it).isNotEmpty() }.map { group ->
        Entry(GROUP + group.name.lowercase(), heading(group), texts.count(R.plurals.darb_lib_stations, of(group).size),
            Art.Plate(section, if (group == Station.Group.RECITERS) "reciters" else "languages"), plays = false, heading = texts.text(R.string.darb_lib_more_stations))
    }

    override fun entry(id: String): Entry? = folders().firstOrNull { it.id == id }

    private fun of(group: Station.Group) = stations.filter { it.group == group }

    private fun heading(group: Station.Group) = when (group) {
        Station.Group.GENERAL -> texts.text(R.string.darb_lib_radio_general)
        Station.Group.COUNTRY -> texts.text(R.string.darb_lib_radio_country, country)
        Station.Group.LEARNING -> texts.text(R.string.darb_lib_radio_learning)
        Station.Group.RECITERS -> texts.text(R.string.darb_lib_radio_reciters)
        Station.Group.TRANSLATIONS -> texts.text(R.string.darb_lib_radio_translations)
    }

    private fun entry(station: Station, heading: String? = null) = Entry(PREFIX + station.id, station.name, null, art(station), plays = true, heading = heading)

    /** One's own letter where the list is of names, the radio's sign elsewhere. */
    private fun art(station: Station) = Art.Plate(section, when (station.group) {
        Station.Group.RECITERS -> Words.sign(Words.of(station.name.substringBefore('،')).last())
        Station.Group.TRANSLATIONS -> Words.sign(station.words.first())
        else -> "radio"
    })

    override fun queue(id: String): Queue? {
        val station = station(id) ?: return null
        // "Next" goes on to the next station of the same kind.
        val group = of(station.group)
        return Queue.around(group.size, group.indexOf(station)) { track(group[it]) }
    }

    private fun track(station: Station) = Track(PREFIX + station.id, station.name, heading(station.group), url = station.url, art = Photos.of(section, 0), live = true)

    private fun station(id: String): Station? = if (id.startsWith(PREFIX)) id.removePrefix(PREFIX).let { name -> stations.firstOrNull { it.id == name } } else null

    override fun search(words: List<String>): List<Hit> {
        val asked = words.any { it in COMMON }
        val wanted = words.filter { it !in COMMON }
        if (wanted.isEmpty()) return if (!asked) emptyList() else list(section.id).orEmpty().firstOrNull { it.plays }?.let { listOf(Hit(it, Words.WHOLE)) }.orEmpty()
        // A reciter's own station comes after his recitations, unless a station was asked for.
        return stations.mapNotNull { station ->
            val score = Words.score(wanted, station.words.filter { it !in COMMON })
            if (score == 0) null else Hit(entry(station, texts.text(R.string.darb_lib_found_stations)), if (asked) score + 10 else score - 15)
        }.sortedByDescending { it.score }.take(FOUND)
    }

    private companion object {
        const val PREFIX = "radio/"
        const val GROUP = "radio/g/"
        const val RECENT = 3
        const val FOUND = 15
        val COMMON = listOf("إذاعة", "أذاعة", "الإذاعة", "راديو", "الراديو", "محطة", "radio").map(Words::plain).toSet()
    }
}
