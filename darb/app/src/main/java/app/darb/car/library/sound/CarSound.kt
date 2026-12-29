package app.darb.car.library.sound

import net.prototux.aare.aap.pcm.PcmFormat
import net.prototux.aare.audio.PcmSource

/**
 * The way from Darb's library to the car's media channel.
 *
 * The library's player doesn't play on the phone while a car listens: the car is its sound output
 * ([CarAudioOutput]), and what the car has taken is the player's clock. So there's nothing to
 * capture and no consent to ask, the phone stays silent, and no word is lost while the car opens its
 * stream, pauses, or gives way to a navigation prompt: the player waits where it is.
 */
internal object CarSound {
    /** The output of what plays now: the one the car reads. */
    @Volatile private var current: CarAudioOutput? = null

    fun opened(output: CarAudioOutput) { current = output }

    fun closed(output: CarAudioOutput) { if (current === output) current = null }

    /** The car session's side: the sound at the pace it plays, silence while there is none. */
    class Source(
        private val format: PcmFormat,
        private val nanoTime: () -> Long = System::nanoTime,
        private val sleepNanos: (Long) -> Unit = { Thread.sleep(it / 1_000_000, (it % 1_000_000).toInt()) },
    ) : PcmSource {
        /** When the next read is due, or null before the first. */
        private var due: Long? = null
        @Volatile private var closed = false

        override fun start(): Boolean {
            // What the last stream left unplayed in the car is said again.
            replay()
            return true
        }

        override fun read(buf: ByteArray, offset: Int, length: Int): Int {
            if (closed) return -1
            val len = length - length % format.bytesPerFrame
            if (len <= 0) return 0
            val now = nanoTime()
            // The first read, or the reader waited for the car: start from now, not in a burst.
            val start = due?.takeIf { now - it < MAX_LATE_NANOS } ?: now
            val wait = start - LEAD_NANOS - now
            if (wait > 0) sleepNanos(wait)
            if (closed) return -1
            due = start + format.nanosFor(len)
            val got = current?.takeIf { it.format == format }?.take(buf, offset, len) ?: 0
            buf.fill(0, offset + got, offset + len)
            return len
        }

        override fun replay() { current?.rewind() }

        override fun release() { closed = true }

        private companion object {
            /** Reads run this far ahead of real time, so the car's buffer stays fed. */
            const val LEAD_NANOS = 40_000_000L
            const val MAX_LATE_NANOS = 200_000_000L
        }
    }
}
