package app.darb.car.library

import app.darb.car.library.signs.Photos
import net.prototux.aare.R
import org.json.JSONObject
import java.text.Collator
import java.util.Locale

class Surah(val number: Int, val name: String, val meccan: Boolean, val pages: Int)

/** One reciter's recording of the Quran, or of some of it. */
class Recitation(val id: Int, val name: String, private val server: String, val surahs: List<Int>) {
    lateinit var reciter: Reciter
        internal set

    fun url(surah: Int): String = server + String.format(Locale.ROOT, "%03d.mp3", surah)

    val murattal: Boolean = "مرتل" in name
    /** Hafs, murattal: what nearly everyone means by "the Quran by so-and-so". */
    val usual: Boolean = murattal && "حفص" in name
}

class Reciter(val id: Int, val name: String, val recitations: List<Recitation>) {
    init { recitations.forEach { it.reciter = this } }

    val words: List<String> = Words.of(name)

    /** The letter he's found under. */
    val letter: String = Words.sign(words.first())

    /** The one letter that stands for him on a sign: his family name's. */
    val initial: String = Words.sign(words.last())
}

/** The reciters and surahs of mp3quran.net, as its lists give them. */
class Quran(val reciters: List<Reciter>, val surahs: List<Surah>) {
    private val recitations = reciters.flatMap { it.recitations }.associateBy { it.id }

    fun reciter(id: Int): Reciter? = reciters.firstOrNull { it.id == id }
    fun recitation(id: Int): Recitation? = recitations[id]
    fun surah(number: Int): Surah? = surahs.getOrNull(number - 1)

    companion object {
        /** From the site's two answers (api/v3/reciters and api/v3/suwar), or null if they aren't whole. */
        fun parse(reciters: String, suwar: String): Quran? {
            val surahs = surahs(suwar)
            if (surahs.size != 114 || surahs.withIndex().any { (i, s) -> s.number != i + 1 }) return null
            val list = JSONObject(reciters).getJSONArray("reciters")
            val known = (0 until list.length()).mapNotNull { i ->
                val r = list.getJSONObject(i)
                val recordings = r.optJSONArray("moshaf") ?: return@mapNotNull null
                val recitations = (0 until recordings.length()).mapNotNull { j ->
                    val m = recordings.getJSONObject(j)
                    val server = m.optString("server").takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: return@mapNotNull null
                    val numbers = m.optString("surah_list").split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..114 }
                    Recitation(m.getInt("id"), recitationName(m.optString("name")), server.trimEnd('/') + "/", numbers).takeIf { numbers.isNotEmpty() }
                }
                val name = tidy(r.optString("name"))
                // The usual recitation first, the whole Quran before parts of it.
                if (Words.of(name).isEmpty() || recitations.isEmpty()) null
                else Reciter(r.getInt("id"), name, recitations.sortedWith(compareBy({ !it.usual }, { !it.murattal }, { -it.surahs.size })))
            }
            return if (known.size < 20) null else Quran(known, surahs)
        }

        /** The surahs as the site's list has them (api/v3/suwar), in their order. */
        fun surahs(suwar: String): List<Surah> = JSONObject(suwar).getJSONArray("suwar").let { list ->
            List(list.length()) {
                val s = list.getJSONObject(it)
                val number = s.getInt("id")
                Surah(number, SPELLED[number] ?: tidy(s.getString("name")), s.optInt("makkia") == 1,
                    if (number in ON_ONE_PAGE) 1 else s.optInt("end_page") - s.optInt("start_page") + 1)
            }
        }.sortedBy { it.number }

        /** Where the site's list isn't as the Madinah mushaf has it: these begin and end on one page there, and two names have no hamza. */
        private val ON_ONE_PAGE = setOf(80, 84, 88, 90, 94, 96)
        private val SPELLED = mapOf(82 to "الانفطار", 84 to "الانشقاق")

        /** The vowel marks that a few names carry would only blur them on a car's screen. */
        private fun tidy(name: String) = name.filterNot { it in '\u064B'..'\u065F' }.replace(Regex("\\s+"), " ").trim()

        /** «برواية الدوري عن أبي عمرو - بالجمع- - المصحف المجود»: the site's names, with their dashes in order. */
        private fun recitationName(name: String): String =
            tidy(name).split('-').map { it.trim() }.filter { it.isNotEmpty() }.joinToString("، ")
    }
}

/** The Quran's tab: what was left unfinished, the reciters, and the surahs each of them recites. */
class QuranShelf(
    private val quran: Quran,
    private val places: Places,
    private val texts: Texts,
    /** Friday: the day of Surat al-Kahf. */
    private val friday: () -> Boolean = { false },
) : Shelf {
    override val section = Section.QURAN

    override fun list(id: String): List<Entry>? = when {
        id == ROOT -> first()
        id == ALL -> letters()
        id.startsWith(LETTER) -> quran.reciters.filter { it.letter == id.removePrefix(LETTER) }.sortedWith(byName).map { entry(it) }.ifEmpty { null }
        id.startsWith(RECITER) -> id.removePrefix(RECITER).toIntOrNull()?.let(quran::reciter)?.let { reciter ->
            reciter.recitations.singleOrNull()?.let(::surahs) ?: reciter.recitations.map(::entry)
        }
        id.startsWith(RECITATION) -> id.removePrefix(RECITATION).toIntOrNull()?.let(quran::recitation)?.let(::surahs)
        else -> null
    }

    override fun entry(id: String): Entry? = when {
        id == ALL -> all()
        id.startsWith(LETTER) -> letters().firstOrNull { it.id == id }
        id.startsWith(RECITER) -> id.removePrefix(RECITER).toIntOrNull()?.let(quran::reciter)?.let { entry(it) }
        id.startsWith(RECITATION) -> id.removePrefix(RECITATION).toIntOrNull()?.let(quran::recitation)?.let(::entry)
        else -> null
    }

    private fun first(): List<Entry> = buildList {
        val left = unfinished()
        left.mapTo(this) { (recitation, surah) -> track(recitation, surah).let { entry(it, recitation, texts.text(R.string.darb_lib_continue)) } }
        if (friday() && left.none { (_, surah) -> surah == KAHF }) {
            preferred(KAHF).firstOrNull()?.let { add(entry(track(it, KAHF), it, texts.text(R.string.darb_lib_friday))) }
        }
        for ((heading, ids) in FEATURED) ids.mapNotNullTo(this) { id -> quran.reciter(id)?.let { entry(it, texts.text(heading)) } }
        add(all())
    }

    private fun all() = Entry(ALL, texts.text(R.string.darb_lib_all_reciters), texts.count(R.plurals.darb_lib_reciters, quran.reciters.size),
        Art.Plate(section, "letters"), plays = false, heading = texts.text(R.string.darb_lib_everyone), opensTiles = true)

    private fun letters(): List<Entry> = quran.reciters.groupBy { it.letter }.toSortedMap(collator).map { (letter, reciters) ->
        Entry(LETTER + letter, letter, texts.count(R.plurals.darb_lib_reciters, reciters.size), Art.Plate(section, letter), plays = false)
    }

    private fun surahs(recitation: Recitation): List<Entry> = recitation.surahs.mapNotNull(quran::surah).map { surah ->
        val id = id(recitation, surah.number)
        Entry(id, surah.name, texts.text(if (surah.meccan) R.string.darb_lib_meccan else R.string.darb_lib_medinan) + SEPARATOR +
            texts.count(R.plurals.darb_lib_pages, surah.pages), Art.Plate(section, surah.number.toString()), plays = true, heard = places.heard(id))
    }

    /** The surahs left before their end, one for each recitation. */
    private fun unfinished(): List<Pair<Recitation, Int>> = places.recent(SURAH)
        .filter { id -> (places.of(id)?.durationMs ?: 0).let { it <= 0 || Places.keepsPlace(id, it) } || id == places.last(SURAH) }
        .mapNotNull(::parse).distinctBy { (recitation, _) -> recitation.id }.take(RECENT)

    override fun queue(id: String): Queue? {
        val (recitation, surah) = parse(id) ?: return null
        val at = recitation.surahs.indexOf(surah)
        return Queue(recitation.surahs.map { track(recitation, it) }, at)
    }

    /** The recitation and the surah of a track's id, if they're still in the lists. */
    private fun parse(id: String): Pair<Recitation, Int>? {
        if (!id.startsWith(SURAH)) return null
        val (recitationId, number) = id.removePrefix(SURAH).split('/').mapNotNull(String::toIntOrNull).takeIf { it.size == 2 } ?: return null
        val recitation = quran.recitation(recitationId) ?: return null
        return if (number in recitation.surahs) recitation to number else null
    }

    private fun track(recitation: Recitation, surah: Int) = Track(id(recitation, surah),
        texts.text(R.string.darb_lib_surah, quran.surah(surah)?.name ?: surah), recitation.reciter.name, recitation.name,
        recitation.url(surah), Photos.of(section, surah))

    private fun entry(track: Track, recitation: Recitation, heading: String) =
        Entry(track.id, track.title, recitation.reciter.name, track.art, plays = true, heading = heading, heard = places.heard(track.id))

    private fun entry(reciter: Reciter, heading: String? = null) = Entry(RECITER + reciter.id, reciter.name,
        if (reciter.recitations.size == 1) told(reciter.recitations[0]) else texts.count(R.plurals.darb_lib_recitations, reciter.recitations.size),
        Art.Plate(section, reciter.initial), plays = false, heading = heading)

    /** What's worth telling of a reciter's only recitation: nothing, when it's the usual one and whole. */
    private fun told(recitation: Recitation): String? = listOfNotNull(
        recitation.name.takeIf { !recitation.usual },
        texts.count(R.plurals.darb_lib_surahs, recitation.surahs.size).takeIf { recitation.surahs.size < 114 },
    ).joinToString(SEPARATOR).ifEmpty { null }

    private fun entry(recitation: Recitation) = Entry(RECITATION + recitation.id, recitation.name,
        texts.count(R.plurals.darb_lib_surahs, recitation.surahs.size), Art.Plate(section, Words.sign(Words.of(recitation.name).firstOrNull().orEmpty())), plays = false)

    // ------------------------------------------------------------------ search

    override fun search(words: List<String>): List<Hit> {
        val surahSaid = SURAH_WORD in words
        val wanted = words.filter { it != SURAH_WORD && it !in COMMON }
        // «شغّل القرآن»: go on from where it was left.
        if (wanted.isEmpty()) return if (words.isEmpty()) emptyList() else goOn()
        val hits = ArrayList<Hit>()
        val (surah, rest) = surahIn(wanted, surahSaid)
        // Asked for by name, or the only thing said: the surah comes before a reciter called Muhammad or Yusuf.
        if (surah != null) {
            val said = reciters(rest).mapNotNull { (reciter, _) -> reciter.recitations.firstOrNull { surah.number in it.surahs } }
            // A surah that was named is better said by another than not at all.
            val by = said.ifEmpty { if (surahSaid || rest.isEmpty()) preferred(surah.number) else emptyList() }.take(SURAH_CHOICES)
            val score = if (rest.isEmpty() || surahSaid && said.isNotEmpty()) Words.WHOLE else SURAH_AND_RECITER
            by.mapTo(hits) { Hit(entry(track(it, surah.number), it, texts.text(R.string.darb_lib_found_surahs)), score) }
        } else if (rest.size == 1 || surahSaid) {
            // Typed so far.
            val typed = Words.bare(rest.joinToString(""))
            quran.surahs.filter { key(it.name).startsWith(typed) }.take(SURAH_CHOICES).mapNotNullTo(hits) { s ->
                preferred(s.number).firstOrNull()?.let { Hit(entry(track(it, s.number), it, texts.text(R.string.darb_lib_found_surahs)), Words.BEGINNING) }
            }
        }
        if (!surahSaid) reciters(wanted, words).take(RECITER_CHOICES).mapTo(hits) { (reciter, score) -> Hit(entry(reciter, texts.text(R.string.darb_lib_found_reciters)), score) }
        return hits
    }

    private fun goOn(): List<Hit> {
        val (recitation, surah) = unfinished().firstOrNull() ?: places.last(SURAH)?.let(::parse) ?: preferred(1).firstOrNull()?.let { it to 1 } ?: return emptyList()
        return listOf(Hit(entry(track(recitation, surah), recitation, texts.text(R.string.darb_lib_continue)), Words.WHOLE))
    }

    /** The surah named in [words], and the other words; the longest name wins («آل عمران»). */
    private fun surahIn(words: List<String>, surahSaid: Boolean): Pair<Surah?, List<String>> {
        for (length in minOf(LONGEST_NAME, words.size) downTo 1) for (from in 0..words.size - length) {
            val said = words.subList(from, from + length)
            val name = said.joinToString("")
            val surah = quran.surahs.firstOrNull { key(it.name) == Words.bare(name) }
                ?: OTHER_NAMES[Words.bare(name)]?.let(quran::surah)
                ?: (if (surahSaid) SAID_AS_SURAH[Words.bare(name)]?.let(quran::surah) ?: quran.surahs.firstOrNull { "و" + Words.of(it.name).joinToString("") == name } else null)
                ?: said.singleOrNull()?.toIntOrNull()?.takeIf { surahSaid || words.size == 1 }?.let(quran::surah)
            if (surah != null) return surah to words.subList(0, from) + words.subList(from + length, words.size)
        }
        return null to words
    }

    private fun key(name: String) = Words.bare(Words.of(name).joinToString(""))

    /** The reciters that [words] fit, or all that was [said]: «القارئ ياسين» is one's whole name. */
    private fun reciters(words: List<String>, said: List<String> = words): List<Pair<Reciter, Int>> = quran.reciters
        .map { it to maxOf(Words.score(words, it.words), Words.score(said, it.words)) }.filter { it.second > 0 }
        .sortedWith(compareBy({ -it.second }, { (r, _) -> known.indexOf(r.id).let { if (it < 0) Int.MAX_VALUE else it } }))

    /** The recitations to choose for [surah] when no one is named: the ones heard before, then the best known. */
    private fun preferred(surah: Int): List<Recitation> {
        val heard = places.recent(SURAH) + listOfNotNull(places.last(SURAH))
        val before = heard.mapNotNull { parse(it)?.first }
        val featured = listOf(DEFAULT_RECITER) + known
        return (before + featured.mapNotNull { quran.reciter(it)?.recitations?.firstOrNull() }).distinctBy { it.reciter.id }.filter { surah in it.surahs }
    }

    private val known = FEATURED.flatMap { it.second }

    companion object {
        const val ROOT = "quran"
        const val ALL = "quran/all"
        private const val LETTER = "quran/l/"
        private const val RECITER = "quran/r/"
        private const val RECITATION = "quran/m/"
        private const val SURAH = "quran/s/"

        fun id(recitation: Recitation, surah: Int) = "$SURAH${recitation.id}/$surah"

        const val SEPARATOR = " · "
        private const val KAHF = 18
        private const val RECENT = 3
        private const val SURAH_CHOICES = 6
        private const val RECITER_CHOICES = 20
        private const val SURAH_AND_RECITER = 70
        private const val DEFAULT_RECITER = 102 // ماهر المعيقلي

        private val SURAH_WORD = Words.plain("سورة")
        private val COMMON = listOf("القرآن", "قرآن", "الكريم", "المصحف", "تلاوة", "تلاوات", "بتلاوة", "قراءة", "بقراءة", "القارئ", "الشيخ", "شيخ", "quran", "surah")
            .map(Words::plain).toSet()

        /** Names that surahs are also called by, or their first words; «جزء عمّ» starts with an-Naba. */
        private val OTHER_NAMES = plain(
            "عم" to 78, "جزء عم" to 78, "عم يتساءلون" to 78, "تبارك" to 67, "جزء تبارك" to 67, "تبارك الذي بيده الملك" to 67, "قد سمع" to 58, "جزء قد سمع" to 58,
            "براءة" to 9, "بني إسرائيل" to 17, "المؤمن" to 40, "حم السجدة" to 41, "الم السجدة" to 32, "الدهر" to 76, "الانشراح" to 94, "ألم نشرح" to 94,
            "اقرأ" to 96, "اقرأ باسم ربك" to 96, "القيمة" to 98, "الزلزال" to 99, "إذا زلزلت" to 99, "التكاثر" to 102, "ألهاكم" to 102, "ألهاكم التكاثر" to 102,
            "لإيلاف" to 106, "لإيلاف قريش" to 106, "إنا أعطيناك" to 108, "إنا أعطيناك الكوثر" to 108, "قل يا أيها الكافرون" to 109,
            "إذا جاء نصر الله" to 110, "إذا جاء نصر الله والفتح" to 110, "اللهب" to 111, "أبي لهب" to 111, "تبت" to 111, "تبت يدا أبي لهب" to 111,
            "الصمد" to 112, "قل هو الله أحد" to 112, "قل أعوذ برب الفلق" to 113, "قل أعوذ برب الناس" to 114, "المعوذات" to 112, "المعوذتين" to 113,
        )

        /** Names that are common words as well: only what comes with «سورة». */
        private val SAID_AS_SURAH = plain(
            "الحمد" to 1, "أم الكتاب" to 1, "فاتحة الكتاب" to 1, "سبحان" to 17, "الملائكة" to 35, "ياسين" to 36, "الشريعة" to 45, "القتال" to 47, "إنا فتحنا" to 48,
            "النساء القصرى" to 65, "ن" to 68, "نون" to 68, "ن والقلم" to 68, "سأل سائل" to 70, "قل أوحي" to 72, "هل أتى" to 76, "عبس وتولى" to 80, "التطفيف" to 83, "ويل للمطففين" to 83,
            "والسماء ذات البروج" to 85, "والسماء والطارق" to 86, "سبح" to 87, "سبح اسم ربك الأعلى" to 87, "هل أتاك" to 88, "إنا أنزلناه" to 97, "لم يكن" to 98, "أرأيت" to 107,
        )
        private const val LONGEST_NAME = 5

        private fun plain(vararg names: Pair<String, Int>): Map<String, Int> = names.associate { (name, surah) -> Words.bare(Words.of(name).joinToString("")) to surah }

        /** The reciters the tab starts with, by mp3quran.net's numbers. */
        val FEATURED: List<Pair<Int, List<Int>>> = listOf(
            R.string.darb_lib_haramain to listOf(54, 31, 102, 62, 217, 92, 76, 109, 74, 43, 67),
            R.string.darb_lib_well_known to listOf(123, 30, 5, 86, 4, 12, 81, 20, 231, 107, 89),
            R.string.darb_lib_masters to listOf(112, 118, 51, 121, 125, 106, 241),
        )

        private val collator: Collator = Collator.getInstance(Locale.forLanguageTag("ar"))
        private val byName = compareBy<Reciter, String>(collator) { it.name }
    }
}
