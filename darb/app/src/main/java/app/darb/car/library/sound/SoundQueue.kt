package app.darb.car.library.sound

import net.prototux.aare.aap.pcm.PcmFormat

/**
 * The player's sound waiting for the car: written by the player's thread, read by the car's audio
 * thread. It also keeps the last moment the car was given: when the car's stream closes (a pause, a
 * prompt), some of that was still unplayed in the car, so the next stream starts by giving it again.
 */
internal class SoundQueue(format: PcmFormat, replayMs: Int = REPLAY_MS) {
    private val frame = format.bytesPerFrame
    private val replayBytes = format.bytesFor(replayMs)
    private var data = ByteArray(format.bytesFor(replayMs + 1_500))
    // Counted in bytes since the start; their places in [data], going around it, are the remainders.
    private var put = 0L
    private var read = 0L
    /** The furthest the car has read: a moment given twice doesn't move it. */
    private var furthest = 0L

    /** Bytes the car hasn't read yet. */
    val pending: Int @Synchronized get() = (put - read).toInt()

    @Synchronized fun put(pcm: ByteArray) {
        val keptFrom = minOf(read, maxOf(0L, furthest - replayBytes))
        val needed = (put - keptFrom + pcm.size).toInt()
        if (needed > data.size) grow(needed)
        around(put, pcm.size) { at, done, n -> pcm.copyInto(data, at, done, done + n) }
        put += pcm.size
    }

    /** Up to [length] bytes into [into]; how many there were. */
    @Synchronized fun take(into: ByteArray, offset: Int, length: Int): Int {
        val count = minOf(length.toLong(), put - read).toInt()
        around(read, count) { at, done, n -> data.copyInto(into, offset + done, at, at + n) }
        read += count
        if (read > furthest) furthest = read
        return count
    }

    /** The car's stream was closed and another starts: it begins a moment back. */
    @Synchronized fun rewind() {
        read = minOf(read, maxOf(0L, furthest - replayBytes, put - data.size))
    }

    /** The stretches of [data] that hold [length] bytes from [from] on. */
    private inline fun around(from: Long, length: Int, stretch: (at: Int, done: Int, n: Int) -> Unit) {
        var done = 0
        while (done < length) {
            val at = ((from + done) % data.size).toInt()
            val n = minOf(length - done, data.size - at)
            stretch(at, done, n)
            done += n
        }
    }

    private fun grow(needed: Int) {
        val size = maxOf(needed, data.size * 2)
        val bigger = ByteArray(size + (frame - size % frame) % frame)
        for (i in maxOf(0L, put - data.size) until put) bigger[(i % bigger.size).toInt()] = data[(i % data.size).toInt()]
        data = bigger
    }

    companion object {
        const val REPLAY_MS = 700
    }
}
