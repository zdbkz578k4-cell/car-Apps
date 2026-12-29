package app.darb.car.library

/**
 * Where each track was left and what was heard to its end, so a long surah, an episode or a book goes
 * on from there. Kept on this phone only.
 */
class Places(private val store: Store? = null, private val clock: () -> Long = System::currentTimeMillis) {
    /** The file it's kept in. */
    interface Store {
        fun read(): String?
        fun write(text: String)
    }

    data class Place(val positionMs: Long, val durationMs: Long, val at: Long, val done: Boolean)

    /** The latest last. */
    private val places = LinkedHashMap<String, Place>()

    init {
        store?.read()?.lineSequence()?.forEach { line ->
            val f = line.split('\t')
            val position = f.getOrNull(1)?.toLongOrNull() ?: return@forEach
            places[f[0]] = Place(position, f.getOrNull(2)?.toLongOrNull() ?: 0, f.getOrNull(3)?.toLongOrNull() ?: 0, f.getOrNull(4) == "1")
        }
    }

    @Synchronized fun of(id: String): Place? = places[id]

    /** How much of [id] was heard, 0 to 1, or null if it wasn't begun. */
    fun heard(id: String): Float? {
        val place = of(id) ?: return null
        return when {
            place.done -> 1f
            place.durationMs <= 0 || place.positionMs < BEGUN_MS -> null
            else -> (place.positionMs.toFloat() / place.durationMs).coerceIn(0.01f, 0.99f)
        }
    }

    /** Where [id] starts: where it was left, less the few seconds that lead back into it. */
    fun start(id: String): Long {
        val place = of(id) ?: return 0
        if (place.done || !keepsPlace(id, place.durationMs) || place.positionMs < BEGUN_MS) return 0
        return place.positionMs - LEAD_IN_MS
    }

    /** What was heard last under [prefix], and isn't at its end, the latest first. */
    @Synchronized fun recent(prefix: String): List<String> =
        places.entries.filter { it.key.startsWith(prefix) && !it.value.done }.map { it.key }.asReversed()

    /** What was heard last, to its end or not, or null. */
    @Synchronized fun last(prefix: String = ""): String? = places.keys.lastOrNull { it.startsWith(prefix) }

    /** [id] is at [positionMs] of [durationMs] (0 if it isn't known: a broadcast). */
    @Synchronized fun save(id: String, positionMs: Long, durationMs: Long) {
        val done = durationMs > 0 && positionMs >= durationMs - minOf(END_MS, durationMs / 20)
        put(id, Place(positionMs.coerceAtLeast(0), durationMs, clock(), done))
    }

    /** [id] was heard to its end. */
    @Synchronized fun finish(id: String, durationMs: Long) = put(id, Place(durationMs, durationMs, clock(), done = true))

    private fun put(id: String, place: Place) {
        places.remove(id)
        places[id] = place
        while (places.size > KEPT) places.remove(places.keys.first())
        store?.write(places.entries.joinToString("\n") { (key, p) -> "$key\t${p.positionMs}\t${p.durationMs}\t${p.at}\t${if (p.done) 1 else 0}" })
    }

    companion object {
        private const val KEPT = 400
        private const val BEGUN_MS = 15_000L
        private const val LEAD_IN_MS = 3_000L
        /** This close to its end (or a twentieth of it, for a short one), it was heard. */
        private const val END_MS = 30_000L
        private const val LONG_SURAH_MS = 10 * 60_000L

        /** A short surah is said from its beginning; everything longer goes on from where it was left. */
        fun keepsPlace(id: String, durationMs: Long): Boolean = when (Section.ofMediaId(id)) {
            Section.QURAN -> durationMs >= LONG_SURAH_MS
            Section.RADIO -> false
            else -> true
        }
    }
}
