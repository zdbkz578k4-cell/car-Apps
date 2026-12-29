package app.darb.car.library

import net.prototux.aare.R

/** Darb's library: its four sections side by side, as the car screen's tabs. Unchanging: a refresh makes a new one. */
class Library(val shelves: List<Shelf>, private val texts: Texts) {
    /** The tabs, in [Section]'s order. */
    fun tabs(): List<Entry> = shelves.map { shelf ->
        Entry(shelf.section.id, texts.text(title(shelf.section)), plays = false, art = null, opensTiles = shelf is ShowsShelf)
    }

    fun list(id: String): List<Entry>? = shelf(id)?.list(id)

    /** What the list [id] is called where it's opened from. */
    fun entry(id: String): Entry? = tabs().firstOrNull { it.id == id } ?: shelf(id)?.entry(id)

    /** The queue that choosing [id] starts, or null if it isn't there any more. */
    fun queue(id: String): Queue? = shelf(id)?.queue(id)

    /** What a search or a spoken command finds, best first; what belongs under one heading stays together. */
    fun search(text: String): List<Entry> {
        val words = Words.wanted(text)
        if (words.isEmpty()) return emptyList()
        val hits = shelves.flatMap { it.search(words) }
        val best = hits.groupBy { it.entry.heading }.mapValues { (_, under) -> under.maxOf { it.score } }
        // Sorting is stable: equal scores keep their section's order.
        return hits.sortedWith(compareBy({ -best.getValue(it.entry.heading) }, { hit -> hits.indexOfFirst { it.entry.heading == hit.entry.heading } }, { -it.score })).map { it.entry }
    }

    /** What to play for [entry]: itself, or the first thing to play in what it opens. */
    fun plays(entry: Entry): String? {
        if (entry.plays) return entry.id
        val list = list(entry.id).orEmpty()
        // A show's first part that wasn't heard yet, or simply its first.
        val first = list.firstOrNull { it.plays && it.heard != 1f } ?: list.firstOrNull { it.plays }
        return first?.id ?: list.firstNotNullOfOrNull(::plays)
    }

    private fun shelf(id: String): Shelf? = Section.ofMediaId(id)?.let { section -> shelves.firstOrNull { it.section == section } }

    companion object {
        const val ROOT = "darb"

        fun title(section: Section): Int = when (section) {
            Section.QURAN -> R.string.darb_sign_quran
            Section.PODCAST -> R.string.darb_sign_podcast
            Section.ADAB -> R.string.darb_sign_adab
            Section.RADIO -> R.string.darb_sign_radio
        }
    }
}
