package app.darb.car.library.player

/**
 * Tells a player that's stuck from one that waits for the network: a stuck one has plenty loaded
 * ahead and stays where it is. On a phone so busy that a call between processes takes over a second,
 * Android drops what came with the call; a decoder that lost its sound that way never gives more, and
 * the player would wait for good.
 */
internal class StuckSound {
    /** Twice as long after each time, so that a phone that's only slow to begin gets there. */
    private var patienceMs = FIRST_MS
    private var place = -1L
    private var since = 0L

    /** Asked now and then while it waits at [positionMs] with [aheadMs] loaded after it: whether to begin again from there. */
    fun at(now: Long, positionMs: Long, aheadMs: Long): Boolean {
        if (aheadMs < ENOUGH_MS || positionMs != place) {
            place = positionMs
            since = now
            return false
        }
        if (now - since < patienceMs) return false
        since = now
        patienceMs = (patienceMs * 2).coerceAtMost(FIRST_MS * 8)
        return true
    }

    /** It doesn't wait any more. */
    fun plays() { place = -1L }

    /** It has played well for a while: what comes next is another trouble. */
    fun settled() { patienceMs = FIRST_MS }

    companion object {
        const val FIRST_MS = 10_000L
        /** More than the player itself waits for before it goes on. */
        const val ENOUGH_MS = 8_000L
    }
}
