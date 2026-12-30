package app.darb.car.library

/** Something of the library on the car's home screen: a touch plays it. [id] is a track's, or a show's, which goes on where it was left. */
data class HomeItem(
    val id: String,
    val section: Section,
    val title: String,
    val subtitle: String?,
    val art: Art?,
    /** How much of it was heard, 0 to 1; null if it wasn't begun. */
    val heard: Float? = null,
    /** What's left to hear of it, if that's known. */
    val leftMs: Long? = null,
) {
    val short: String get() = short(title)

    companion object {
        private const val PODCAST = "بودكاست "
        private val ASIDE = Regex("""\s*\([^()]*\)\s*$""")

        /** [title] as a small tile says it, whose picture shows what kind of thing it is: "أسمار" for "بودكاست أسمار", and no asides. */
        fun short(title: String): String = title.replace(ASIDE, "").removePrefix(PODCAST).trim().ifEmpty { title }
    }
}

/** What the home screen shows of the library. */
data class HomeShelf(
    /** To go on with: what was left unfinished, the latest first, then ideas until there are [GO_ON]. */
    val goOn: List<HomeItem>,
    /** The first of [goOn] was really left unfinished; otherwise all of them are ideas. */
    val begun: Boolean,
    /** What the listener keeps at hand, the newest first; ideas while there's nothing yet. */
    val atHand: List<HomeItem>,
    /** [atHand] is the listener's own choice. */
    val chosen: Boolean,
    /** What plays now, as the heart would keep it, unless it's kept already; null as well when nothing of the library plays. */
    val canKeep: String?,
) {
    companion object {
        const val GO_ON = 2
        private const val AT_HAND = 6
        private const val KAHF = "سورة الكهف"

        /** The shelf when [playing] is the track that plays (or is paused), which needn't be offered again. */
        fun of(library: Library, places: Places, kept: Kept, playing: String?): HomeShelf {
            val now = playing?.let(Kept::of)
            val left = places.recent("").asSequence()
                .filter { Section.ofMediaId(it).let { s -> s != null && s != Section.RADIO } && Kept.of(it) != now && places.heard(it) != null }
                .filter { id -> Places.keepsPlace(id, places.of(id)?.durationMs ?: 0) }
                .distinctBy(Kept::of).mapNotNull { track(library, places, it) }.take(GO_ON).toList()
            val known = left.mapTo(HashSet()) { Kept.of(it.id) }
            val ideas = shows(library, Section.ADAB).take(1) + shows(library, Section.PODCAST).take(1) + shows(library, Section.ADAB).drop(1)
            val goOn = (left + ideas.filter { it.id !in known && it.id != now }).take(GO_ON)

            val own = kept.all().asSequence().mapNotNull { find(library, places, it) }.take(AT_HAND).toList()
            val atHand = own.ifEmpty { suggested(library, places) }
            return HomeShelf(goOn, left.isNotEmpty(), atHand, own.isNotEmpty(), now?.takeIf { it !in kept })
        }

        private fun shows(library: Library, section: Section): List<HomeItem> =
            library.list(section.id).orEmpty().filter { !it.plays }.map { show(it, section) }

        private fun show(entry: Entry, section: Section) = HomeItem(entry.id, section, entry.title, entry.subtitle, entry.art)

        /** What's kept under [id], if it's still in the lists. */
        private fun find(library: Library, places: Places, id: String): HomeItem? =
            library.entry(id)?.let { show(it, Section.ofMediaId(id) ?: return null) } ?: track(library, places, id)

        private fun track(library: Library, places: Places, id: String): HomeItem? {
            val section = Section.ofMediaId(id) ?: return null
            val track = library.queue(id)?.track ?: return null
            // A show is known by its own name rather than by its part's; a surah by its name.
            val part = section == Section.PODCAST || section == Section.ADAB
            val length = places.of(id)?.durationMs?.takeIf { it > 0 } ?: track.durationMs
            return HomeItem(id, section, if (part) track.artist else track.title, if (part) track.title else track.artist.takeIf { it.isNotEmpty() }, track.art,
                heard = places.heard(id), leftMs = places.of(id)?.let { length - it.positionMs }?.takeIf { it > 0 && length > 0 })
        }

        /** For whoever has just come: the Friday's surah, the radio of the Quran, a podcast. */
        private fun suggested(library: Library, places: Places): List<HomeItem> = listOfNotNull(
            library.search(KAHF).firstOrNull { it.plays && Section.ofMediaId(it.id) == Section.QURAN }?.let { track(library, places, it.id) },
            library.list(Section.RADIO.id).orEmpty().firstOrNull { it.plays }?.let { track(library, places, it.id) },
            shows(library, Section.PODCAST).drop(1).firstOrNull(),
        )
    }
}
