package app.darb.car.library

/**
 * What the listener keeps at hand, by the heart in the player: a touch on the home screen plays it.
 * The newest first; on this phone only.
 */
class Kept(private val store: Places.Store? = null) {
    private val ids = ArrayList<String>()

    init {
        store?.read()?.lineSequence()?.map(String::trim)?.filter { Section.ofMediaId(it) != null && '/' in it }?.distinct()?.take(MOST)?.toCollection(ids)
    }

    @Synchronized fun all(): List<String> = ids.toList()

    @Synchronized operator fun contains(id: String): Boolean = id in ids

    /** Keeps [id], or lets go of it when it was kept; true if it's kept now. */
    @Synchronized fun toggle(id: String): Boolean {
        val keeps = !ids.remove(id)
        if (keeps) {
            ids.add(0, id)
            while (ids.size > MOST) ids.removeAt(ids.lastIndex)
        }
        store?.write(ids.joinToString("\n"))
        return keeps
    }

    companion object {
        private const val MOST = 24

        /** What the heart keeps of a track: a surah as this reciter says it, a station; of a podcast or a book, all of it and not the one part. */
        fun of(trackId: String): String = when (Section.ofMediaId(trackId)) {
            Section.PODCAST, Section.ADAB -> trackId.split('/').take(2).joinToString("/")
            else -> trackId
        }
    }
}
