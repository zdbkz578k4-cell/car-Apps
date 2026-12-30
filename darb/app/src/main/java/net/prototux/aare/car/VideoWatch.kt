package net.prototux.aare.car

/**
 * What the session does about a car screen that may be black, decided apart from the session so
 * it can be tested: asking again for the video focus the car didn't answer, redrawing a
 * projected screen whose encoder went quiet, and (Darb) starting an encoder again that stays
 * quiet. The session keeps the timers and does what is returned.
 *
 * The ticks are for one thread (main); [frameAt] is for any thread. Times are from one monotonic
 * clock (ms).
 */
class VideoWatch(
    private val focusRetries: Int = 3,
    /** How long to wait for the car's answer, after the video's start and after each ask. */
    val focusRetryMs: Long = 3_000L,
    /** A projected screen with no new frame for longer than this gets redrawn. */
    private val stallMs: Long = 1_000L,
    /** How often to look for a stall, while there is a projection. */
    val stallCheckMs: Long = 500L,
    /**
     * Darb: a screen that was redrawn and still gave no frame for this long has an encoder that's
     * stuck. On a phone so busy that a call between processes takes over a second, Android loses
     * what it passed along with it, and an encoder whose pictures never come back takes no more.
     * Time in which the ticks themselves were held up doesn't count: nothing was redrawn in it.
     */
    private val stuckMs: Long = 8_000L,
) {
    sealed interface FocusAction {
        /** Nothing to do, and nothing more to wait for. */
        data object None : FocusAction

        /** Ask the car again (the [n]th time of [of]), then look again in [focusRetryMs]. */
        data class AskFocus(val n: Int, val of: Int) : FocusAction {
            val line: String get() = "video focus: no answer from the car, asking again ($n/$of)"
        }

        /** The car never answered: no more asking. The session may start the video anyway. */
        data object GaveUp : FocusAction {
            fun line(startedAnyway: Boolean): String =
                if (startedAnyway) "video focus: the car never answered, starting the video anyway"
                else "video focus: the car never answered"
        }
    }

    sealed interface StallAction {
        data object None : StallAction

        /** Redraw the car screen. [line] is for the log, at the first redraw of a stall only. */
        data class Redraw(val quietMs: Long, val first: Boolean) : StallAction {
            val line: String?
                get() = if (first) "video: no frame from the encoder for $quietMs ms; redrawing the car screen" else null
        }

        /** Darb: redrawing didn't help: start the encoder again. */
        data class Restart(val quietMs: Long) : StallAction {
            val line: String get() = "video: still no frame from the encoder after $quietMs ms; starting it again"
        }
    }

    private var focusAsks = 0
    private var gaveUp = false

    /** The video started (again): the asks count from zero. */
    fun onVideoStart() {
        focusAsks = 0
        gaveUp = false
    }

    /** [focusRetryMs] after the video's start or the last ask. [focusHeard]: the car said anything about the focus. */
    fun onFocusTick(focusHeard: Boolean): FocusAction {
        if (focusHeard || gaveUp) return FocusAction.None
        if (focusAsks >= focusRetries) {
            gaveUp = true
            return FocusAction.GaveUp
        }
        focusAsks++
        return FocusAction.AskFocus(focusAsks, focusRetries)
    }

    /** When the encoder last produced a frame, or when its silence started to count. */
    @Volatile private var lastFrameMs = 0L
    private var stalled = false
    /** Darb: the silence that ends in a new encoder: twice as long after each, so that a phone that's only slow isn't kept busy with them. */
    private var patienceMs = stuckMs
    private var restartedMs: Long? = null
    /** Darb: the silence so far, a long pause between two ticks counted as two ticks, and the last one looked at. */
    private var waitedMs = 0L
    private var tickMs = 0L

    /**
     * A frame came out of the encoder. Also where the count starts: the projection shown, or the
     * car's focus answer (the encoder is paused while the car shows its own screen). Any thread.
     */
    fun frameAt(nowMs: Long) { lastFrameMs = nowMs }

    /** Every [stallCheckMs]. [focused]: the car shows the projection. */
    fun onStallTick(nowMs: Long, focused: Boolean): StallAction {
        val quiet = nowMs - lastFrameMs
        // From the last frame, or from the last tick if none came since.
        if (!focused || lastFrameMs >= tickMs) waitedMs = 0
        if (focused) waitedMs += (nowMs - maxOf(tickMs, lastFrameMs)).coerceAtMost(stallCheckMs * 2)
        tickMs = nowMs
        if (focused && waitedMs > patienceMs) {
            patienceMs = (patienceMs * 2).coerceAtMost(stuckMs * 8)
            restartedMs = nowMs
            stalled = false
            lastFrameMs = nowMs // the new one's silence counts from here
            return StallAction.Restart(quiet)
        }
        if (focused && quiet > stallMs) {
            val first = !stalled
            stalled = true
            return StallAction.Redraw(quiet, first)
        }
        // A screen the car doesn't show keeps its stall: frames end it, not the focus going away.
        if (quiet <= stallMs) {
            stalled = false
            // It has worked for a while since it was started again: what comes next is another trouble.
            restartedMs?.let { if (nowMs - it > stuckMs * 8) { restartedMs = null; patienceMs = stuckMs } }
        }
        return StallAction.None
    }
}
