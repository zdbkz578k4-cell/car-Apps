package app.darb.car.library

import android.content.Context
import android.util.Log
import app.darb.car.countryHere
import app.darb.car.library.signs.Covers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.Calendar
import java.util.Locale

/**
 * The library's lists on this phone. They start from what the app carries, so there's something to
 * hear from the first moment, and follow the sites they come from: once a week for the reciters and
 * the stations, and a podcast's own feed when it's opened. The podcasts' covers are read once.
 */
internal class Content(private val context: Context, private val places: Places, private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis) {
    private val texts = AppTexts(context, clock)
    private val folder = File(context.filesDir, "darb")
    private val library = MutableStateFlow<Library?>(null)
    private val changed = MutableSharedFlow<String>(extraBufferCapacity = 32)

    /** The lists that aren't what they were, by their ids. */
    val changes: SharedFlow<String> = changed

    // What the library is made of; changed only under [building].
    private val building = Mutex()
    private lateinit var quran: Quran
    private lateinit var stations: List<Station>
    /** The country the phone is in, and its own stations. */
    private val here = countryHere(context)
    private var country: List<Station> = emptyList()
    private lateinit var shows: List<Show>
    private val stationsHere = "country-$here.json"
    /** The shows whose feed is being read. */
    private val reading = HashSet<String>()

    /** The library as it is now; null until it's there. */
    val now: StateFlow<Library?> = library

    /** The library as it is now, once it's there. */
    suspend fun library(): Library = library.filterNotNull().first()

    fun start() {
        scope.launch(Dispatchers.IO) {
            building.withLock {
                quran = kept(RECITERS) { Quran.parse(it, asset(SUWAR)) }
                stations = kept(RADIOS) { Station.parse(it) }
                country = runCatching { File(folder, stationsHere).takeIf(File::exists)?.readText()?.let(Station::parseCountry) }.getOrNull().orEmpty()
                shows = Show.parse(asset(CATALOG)).map { show -> if (show.feed == null) show else feedFile(show).read()?.let { show.with(it.feed) } ?: show }
                build()
            }
            follow()
            covers()
        }
    }

    /** What the site said last, if it was kept and is whole, or what the app carries. */
    private fun <T : Any> kept(name: String, parse: (String) -> T?): T {
        val file = File(folder, name)
        if (file.exists()) runCatching { parse(file.readText()) }.getOrNull()?.let { return it }
        return checkNotNull(parse(asset(name))) { "the app's own $name" }
    }

    private fun asset(name: String) = context.assets.open("darb/$name").bufferedReader().use { it.readText() }
    private fun feedFile(show: Show) = FeedFile(File(folder, "feeds/${show.id}.json"))

    private fun build() {
        library.value = Library(listOf(
            QuranShelf(quran, places, texts) { Calendar.getInstance().apply { timeInMillis = clock() }.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY },
            ShowsShelf(Section.PODCAST, shows, places, texts),
            ShowsShelf(Section.ADAB, shows, places, texts),
            RadioShelf(stations + country, places, texts, Locale("", here).getDisplayCountry(context.resources.configuration.locales[0])),
        ), texts)
    }

    /** The reciters' and the stations' sites, if what's here is a week old. */
    private suspend fun follow() {
        refresh(RECITERS, listOf("$MP3QURAN/reciters?language=ar"), Section.QURAN) { text -> Quran.parse(text, asset(SUWAR))?.let { quran = it } }
        refresh(RADIOS, listOf("$MP3QURAN/radios?language=ar"), Section.RADIO) { text -> Station.parse(text)?.let { stations = it } }
        if (here.length == 2) refresh(stationsHere, RADIO_BROWSER.map { "https://$it.api.radio-browser.info/json/stations/bycountrycodeexact/$here?hidebroken=true&order=clickcount&reverse=true&limit=80" },
            Section.RADIO) { text -> Station.parseCountry(text).takeIf { it.isNotEmpty() }?.let { country = it } }
    }

    /** Reads a list from the first of [urls] that answers, and keeps it if [use] could use it. */
    private suspend fun refresh(name: String, urls: List<String>, section: Section, use: (String) -> Any?) {
        val file = File(folder, name)
        if (clock() - file.lastModified() < WEEK_MS) return
        for (url in urls) {
            val answer = Web.get(url) { it.bufferedReader().readText() }
            if (answer !is Web.Answer.New) continue
            building.withLock {
                val used = runCatching { use(answer.value) }.getOrNull() ?: return@withLock null
                file.replaceWith(answer.value)
                build()
                used
            } ?: continue
            Log.i(TAG, "$name: read again")
            changed.emit(section.id)
            return
        }
    }

    private val covering = Mutex()

    /** The covers that aren't here yet. */
    private suspend fun covers() {
        if (!covering.tryLock()) return
        try {
            val new = HashSet<Section>()
            var failed = 0
            for (show in shows) {
                val cover = show.cover?.takeIf { !Covers.kept(context, it) } ?: continue
                // One may be gone from its site; two are a road without a network.
                if (Covers.fetch(context, cover)) new += show.section else if (++failed == 2) break
            }
            new.forEach { changed.emit(it.id) }
        } finally {
            covering.unlock()
        }
    }

    /** The list [id] was opened: if it's a podcast's, see whether there's something new in its feed. */
    fun opened(id: String) {
        scope.launch(Dispatchers.IO) {
            library()
            if (id == Section.PODCAST.id || id == Section.ADAB.id) return@launch covers()
            val name = id.substringAfter('/', "").takeIf { it.isNotEmpty() && '/' !in it } ?: return@launch
            val show = shows.firstOrNull { it.id == name && it.section == Section.ofMediaId(id) } ?: return@launch
            val feed = show.feed ?: return@launch
            synchronized(reading) { if (!reading.add(name)) return@launch }
            try {
                val file = feedFile(show)
                val kept = file.read()
                if (kept != null && clock() - kept.readAt < FEED_MS) return@launch
                when (val answer = Web.get(feed, kept?.version) { Feed.read(it).takeIf { read -> read.episodes.isNotEmpty() } }) {
                    is Web.Answer.New -> {
                        file.write(FeedFile.Kept(answer.value, clock(), answer.version))
                        building.withLock {
                            shows = shows.map { if (it.id == name) it.with(answer.value) else it }
                            build()
                        }
                        changed.emit(id)
                    }
                    Web.Answer.Unchanged -> if (kept != null) file.write(FeedFile.Kept(kept.feed, clock(), kept.version))
                    Web.Answer.Failed -> {}
                }
            } finally {
                synchronized(reading) { reading.remove(name) }
            }
        }
    }

    companion object {
        private const val TAG = "DarbContent"
        private const val RECITERS = "reciters.json"
        private const val SUWAR = "suwar.json"
        private const val RADIOS = "radios.json"
        /** Copied from the Adab app by the build (copyAdabCatalog in build.gradle.kts). */
        private const val CATALOG = "adab_catalog.json"
        private const val MP3QURAN = "https://www.mp3quran.net/api/v3"
        /** Radio Browser's servers, one as good as another. */
        private val RADIO_BROWSER = listOf("all", "de1", "de2", "fi1")
        private const val WEEK_MS = 7 * 24 * 3_600_000L
        private const val FEED_MS = 3 * 3_600_000L
    }
}
