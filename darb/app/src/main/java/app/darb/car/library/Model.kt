package app.darb.car.library

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/** A row or a tile of the library: what its lists are made of, before it becomes media3's (see MediaItems.kt). */
data class Entry(
    /** Starts with its section's name (see [Section.ofMediaId]). */
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val art: Art? = null,
    /** It plays when it's chosen; otherwise it opens. */
    val plays: Boolean,
    /** The heading it stands under, together with its neighbours of the same one. */
    val heading: String? = null,
    /** How much of it has been heard, 0 to 1; null if it wasn't begun. */
    val heard: Float? = null,
    /** The lists it opens are shown as tiles with big pictures, not as rows. */
    val opensTiles: Boolean = false,
)

/** The picture of a row, a tile or what plays. */
sealed interface Art {
    /** A picture on the web, a podcast's cover; [until] it's been read, one of ours. See signs/Covers. */
    data class Web(val url: String, val until: Photo) : Art

    /** A photograph of its section's, the [which]th of them (see signs/Finish and signs/Photos). */
    data class Photo(val section: Section, val which: Int) : Art

    /**
     * What stands before a row of a list, drawn on the phone (see signs/SignPainter): [face] is a
     * surah's number, one letter, or the name of a symbol (see signs/SignFace).
     */
    data class Plate(val section: Section, val face: String) : Art
}

/** Something that plays: one item of the queue. */
data class Track(
    /** The [Entry]'s own id. */
    val id: String,
    val title: String,
    /** Who's heard: the reciter, the podcast, the kind of station. */
    val artist: String,
    /** In what: the recitation, the podcast's author. */
    val album: String? = null,
    val url: String,
    val art: Art? = null,
    val durationMs: Long = 0,
    /** A broadcast: there's no going back in it. */
    val live: Boolean = false,
)

/** What a choice starts: the track itself, among the ones before and after it in its list. */
class Queue(val tracks: List<Track>, val at: Int) {
    init { require(at in tracks.indices) }

    val track: Track get() = tracks[at]

    companion object {
        private const val BEFORE = 20
        private const val AFTER = 100

        /** The queue around place [at] of a list of [size], cut to what the car screen and the phone's memory need. */
        fun around(size: Int, at: Int, track: (Int) -> Track): Queue {
            val from = maxOf(0, at - BEFORE)
            return Queue((from until minOf(size, at + AFTER + 1)).map(track), at - from)
        }
    }
}

/** Something a search found; the higher the [score], the better it fits (see [Words.score]). */
class Hit(val entry: Entry, val score: Int)

/** One section's part of the library: its lists, what plays when something in them is chosen, and what a search finds. */
interface Shelf {
    val section: Section

    /** The list that [id] opens, or null if there's no such list here. */
    fun list(id: String): List<Entry>?

    /** What [id], one of its lists, is called where it's opened from; null if there's no such list here. */
    fun entry(id: String): Entry?

    /** The queue that choosing [id] starts, or null if there's no such track here. */
    fun queue(id: String): Queue?

    /** What fits [words], a search's or a spoken command's (see [Words.of]). */
    fun search(words: List<String>): List<Hit>
}

/** The library's own words, from the app's strings, and its dates and lengths. */
interface Texts {
    fun text(@StringRes id: Int, vararg args: Any): String
    fun count(@PluralsRes id: Int, count: Int): String

    /** A day, as short as it can be told. */
    fun day(epochMs: Long): String

    /** How long something is. */
    fun length(ms: Long): String
}
