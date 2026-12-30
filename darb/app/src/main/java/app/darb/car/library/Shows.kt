package app.darb.car.library

import app.darb.car.library.signs.Photos
import net.prototux.aare.R
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.security.MessageDigest

/** One part of a podcast, a book or a series of lessons. */
class Episode(val url: String, val title: String, val durationMs: Long = 0, /** When it was published; 0 if unknown. */ val publishedMs: Long = 0) {
    /** The same for the same recording, wherever its address was read: see [key]. */
    val key: String = key(url)

    companion object {
        /**
         * What identifies a recording: its file's path. Publishers put counters and expiring words
         * in front of it and after it, which differ from one reading of a feed to the next.
         */
        fun key(url: String): String {
            val address = runCatching { URI(url) }.getOrNull()
            val path = address?.rawPath.orEmpty()
            // «/rss/p/counter.example/12/files.example/abc.mp3»: what counts starts after the last host.
            val file = HOST_IN_PATH.findAll(path).lastOrNull()?.let { path.substring(it.range.last) } ?: path
            val what = if (AUDIO_FILE.containsMatchIn(file)) (if (file === path) address?.host.orEmpty() else "") + file else url
            return MessageDigest.getInstance("SHA-1").digest(what.toByteArray()).take(6).joinToString("") { "%02x".format(it) }
        }

        private val HOST_IN_PATH = Regex("/(?:[A-Za-z0-9-]+\\.)+[A-Za-z]{2,}/")
        private val AUDIO_FILE = Regex("\\.(mp3|m4a|aac|ogg|opus|wav)$", RegexOption.IGNORE_CASE)
    }
}

/** A podcast, a book read aloud, a series of lessons. */
class Show(
    val id: String,
    val title: String,
    val author: String,
    val section: Section,
    /** Of history rather than literature. */
    val history: Boolean,
    val cover: String?,
    /** Its own feed, which has its new episodes. */
    val feed: String?,
    /** A book or a serial: from its beginning on. Otherwise the newest episode is first. */
    val inOrder: Boolean,
    /** In the order they're listened to. */
    val episodes: List<Episode>,
) {
    /**
     * This show with what its own [feed] says now: new episodes, dates, addresses. Older ones that
     * the feed has let go of stay as the catalogue has them.
     */
    fun with(feed: Feed): Show {
        val known = episodes.associateBy { it.key }
        val fresh = feed.episodes.map { e -> if (e.durationMs > 0) e else Episode(e.url, e.title, known[e.key]?.durationMs ?: 0, e.publishedMs) }
        val keys = fresh.mapTo(HashSet()) { it.key }
        val titles = fresh.mapTo(HashSet()) { Words.plain(it.title) }
        val newestFirst = if (inOrder) episodes.asReversed() else episodes
        val all = fresh + newestFirst.filter { it.key !in keys && Words.plain(it.title) !in titles }
        val order = inOrder || feed.serial
        return Show(id, title, author, section, history, cover, this.feed, order, if (order) all.asReversed() else all)
    }

    companion object {
        /** The Adab app's catalogue (see copyAdabCatalog in build.gradle.kts), shared out between the podcasts' tab and the literature's. */
        fun parse(catalog: String): List<Show> {
            val root = JSONObject(catalog)
            val feeds = root.getJSONArray("podcastFeeds").objects().associateBy { it.getString("seriesId") }
            return root.getJSONArray("audios").objects().groupBy { it.getString("seriesId") }.map { (id, parts) ->
                val feed = feeds[id]
                val podcast = id in PODCASTS
                val inOrder = !podcast || id in SERIALS
                val author = parts[0].optString("author").trim()
                val name = parts[0].optString("seriesTitle").trim()
                // The catalogue has each series from its first part to its last.
                val episodes = parts.map { Episode(it.getString("url"), it.optString("title").trim(), it.optLong("durationSec") * 1000) }
                Show(id, clean(name, "", author) ?: name, author, if (podcast) Section.PODCAST else Section.ADAB, parts[0].optString("category") == "history",
                    feed?.optString("artworkUrl")?.takeIf { it.startsWith("https://") }, feed?.optString("rssUrl")?.takeIf { it.startsWith("https://") },
                    inOrder, if (inOrder) episodes else episodes.asReversed())
            }
        }

        private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

        /** The series that are podcasts; the rest are the literature tab's. */
        private val PODCASTS = setOf("podcast_asmar", "podcast_atlal", "podcast_alsahood", "podcast_rouh_alqaseed", "podcast_bayt_alqaseed",
            "podcast_isaloo_altarikh", "podcast_taraneem", "podcast_adab_pod", "podcast_jawalan", "podcast_riwaq", "podcast_1001_sowt",
            "podcast_alf_qissa", "podcast_lisan_arabi", "podcast_mimma_qarat")
        /** The podcasts that tell one thing from its beginning. */
        private val SERIALS = setOf("podcast_1001_sowt", "podcast_rouh_alqaseed")

        /**
         * An episode's title without the name of its show and of its author, which are on the screen
         * already: «العيون في الشعر العربي | بودكاست مع الصاهود». Null if nothing would be left of it.
         */
        fun clean(title: String, show: String, author: String): String? {
            val parts = title.split(PARTS).map { it.trim(' ', '\u200F', '\u200E', '\u00A0') }.filter { it.isNotEmpty() }
            val known = (Words.of(show) + Words.of(author) + FILLERS).map(Words::bare).toSet()
            val kept = parts.filter { part -> Words.of(part).let { words -> words.isEmpty() || !words.all { Words.bare(it) in known } } }
            return if (kept.none { part -> part.any(Char::isLetter) }) null else kept.joinToString(" - ")
        }

        private val PARTS = Regex("\\s*\\|\\s*|\\s+[-–—]\\s*|\\s*[-–—]\\s+")
        private val FILLERS = listOf("بودكاست", "برنامج", "مع", "بصوت", "قراءة", "تقديم", "إعداد", "podcast").map(Words::plain)
    }
}

/** The tab of the podcasts, or of the books and lessons in literature and history: both are shows with parts. */
class ShowsShelf(override val section: Section, shows: List<Show>, private val places: Places, private val texts: Texts) : Shelf {
    private val shows = shows.filter { it.section == section }
    private val bare = this.shows.sortedBy { it.history }.filter { it.cover == null }.map { it.id }
    private val prefix = section.id + "/"

    fun show(id: String): Show? = if (id.startsWith(prefix)) id.removePrefix(prefix).substringBefore('/').let { name -> shows.firstOrNull { it.id == name } } else null

    override fun list(id: String): List<Entry>? {
        if (id == section.id) return first()
        val show = show(id)?.takeIf { id == prefix + it.id } ?: return null
        return show.episodes.map { entry(show, it) }
    }

    private fun first(): List<Entry> = buildList {
        val left = places.recent(prefix).mapNotNull(::parse).distinctBy { (show, _) -> show.id }.take(RECENT)
        left.mapTo(this) { (show, episode) ->
            Entry(id(show, episode), title(show, episode), show.title, art(show), plays = true, heading = texts.text(R.string.darb_lib_continue), heard = places.heard(id(show, episode)))
        }
        shows.sortedBy { it.history }.mapTo(this) { show ->
            entry(show, texts.text(when {
                section == Section.PODCAST -> R.string.darb_lib_shows
                show.history -> R.string.darb_lib_history
                else -> R.string.darb_lib_literature
            }))
        }
    }

    override fun entry(id: String): Entry? = show(id)?.takeIf { id == prefix + it.id }?.let { entry(it, null) }

    private fun entry(show: Show, heading: String?) = Entry(prefix + show.id, show.title, show.author, art(show), plays = false, heading = heading)

    private fun entry(show: Show, episode: Episode): Entry {
        val told = listOfNotNull(episode.publishedMs.takeIf { it > 0 }?.let(texts::day), episode.durationMs.takeIf { it > 0 }?.let(texts::length))
        return Entry(id(show, episode), title(show, episode), told.joinToString(QuranShelf.SEPARATOR).ifEmpty { null }, art(show), plays = true, heard = places.heard(id(show, episode)))
    }

    private fun id(show: Show, episode: Episode) = "$prefix${show.id}/${episode.key}"

    /** Its own cover; the shows without one share the section's photographs out among them, so that neighbours differ. */
    private fun art(show: Show): Art {
        val photo = Photos.of(section, bare.indexOf(show.id).coerceAtLeast(0))
        return show.cover?.let { Art.Web(it, photo) } ?: photo
    }

    /** The part's own title, or its number when it has none but that and the show's name. */
    private fun title(show: Show, episode: Episode): String = Show.clean(episode.title, show.title, show.author)
        ?: NUMBER.find(episode.title)?.let { texts.text(R.string.darb_lib_part, it.value.trimStart('0').ifEmpty { "0" }) }
        ?: episode.title.ifEmpty { show.title }

    override fun queue(id: String): Queue? {
        val (show, episode) = parse(id) ?: return null
        return Queue.around(show.episodes.size, show.episodes.indexOf(episode)) { track(show, show.episodes[it]) }
    }

    private fun track(show: Show, episode: Episode) = Track(id(show, episode), title(show, episode), show.title,
        show.author.takeIf { it.isNotEmpty() && it != show.title }, episode.url, art(show), episode.durationMs)

    /** The show and the part of a track's id, if they're still in the lists. */
    private fun parse(id: String): Pair<Show, Episode>? {
        val show = show(id) ?: return null
        val key = id.substringAfterLast('/')
        return show.episodes.firstOrNull { it.key == key }?.let { show to it }
    }

    override fun search(words: List<String>): List<Hit> {
        val wanted = words.filter { it !in COMMON }
        val found = texts.text(if (section == Section.PODCAST) R.string.darb_lib_found_shows else R.string.darb_lib_found_adab)
        if (wanted.isEmpty()) {
            // «أدب بودكاست» is a show's whole name.
            shows.firstOrNull { words.isNotEmpty() && Words.of(it.title) == words }?.let { return listOf(Hit(entry(it, found), Words.WHOLE)) }
            return if (words.none { it in own }) emptyList() else goOn()
        }
        val hits = ArrayList<Hit>()
        for (show in shows) {
            val title = Words.of(show.title).filter { it !in COMMON }
            val score = Words.score(wanted, title, Words.of(show.author))
            if (score > 0) hits += Hit(entry(show, found), score)
        }
        val parts = ArrayList<Hit>()
        for (show in shows) {
            val also = Words.of(show.title) + Words.of(show.author)
            for (episode in show.episodes) {
                val score = Words.score(wanted, Words.of(title(show, episode)), also)
                // The show's name alone finds the show, not each of its parts.
                if (score > Words.AUTHOR) parts += Hit(Entry(id(show, episode), title(show, episode), show.title, art(show), plays = true,
                    heading = texts.text(R.string.darb_lib_found_parts), heard = places.heard(id(show, episode))), score - PART)
            }
        }
        return hits + parts.sortedByDescending { it.score }.take(PARTS_FOUND)
    }

    /** «شغّل بودكاست»: the one left unfinished, or the newest of the first show. */
    private fun goOn(): List<Hit> = list(section.id).orEmpty().let { list -> list.firstOrNull { it.plays } ?: list.firstOrNull() }
        ?.let { listOf(Hit(it, Words.WHOLE)) }.orEmpty()

    /** The words that name this tab itself. */
    private val own = (if (section == Section.PODCAST) listOf("بودكاست", "podcast") else listOf("أدب", "الأدب", "كتاب")).map(Words::plain).toSet()

    private companion object {
        const val RECENT = 4
        const val PARTS_FOUND = 40
        /** A show named so comes before a part of another one, unless that is its whole title. */
        const val PART = 25
        val NUMBER = Regex("\\d+")
        val COMMON = listOf("بودكاست", "podcast", "برنامج", "حلقة", "حلقات", "كتاب", "أدب", "الأدب").map(Words::plain).toSet()
    }
}
